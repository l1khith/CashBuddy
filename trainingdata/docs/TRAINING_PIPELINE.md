# CashBuddy Gate — Training Pipeline

How the transaction-vs-noise gate is trained, evaluated, and exported.

## 1. Decision record

Full pros and cons for each choice: [TRADEOFFS.md](TRADEOFFS.md).

| Decision | Choice | Why |
|---|---|---|
| Training hardware | Developer laptop | Model is a weight table; GPU adds nothing |
| Colab | Not used | No speed benefit; breaks the offline habit needed once real corrections arrive |
| On-phone training | Not used for the base model | Shipping JSONL to fit a few dozen weights is wasteful; no eval harness on device |
| Runtime adaptation | Keep existing online token learner | `TokenEvidence` + `LikelihoodCalibrator` already learn per user with significance gates |
| Runtime dependency | None beyond Kotlin | No Python, ONNX, TFLite, JNI, or network |
| Model family | Smoothed Naive Bayes log-odds over hashed n-grams (default `nb`) | Fits in a sparse weight table, generalises better than LR on unseen synthetic templates |
| Deployment prior | 0.20 (matches `Priors.P_TRANSACTION`) | Dataset is 50/50; production is far more negative |

Training is a **build-time** step. The app ships only fitted weights.

```
trainingdata/splits/train.jsonl ─┐
trainingdata/splits/val.jsonl   ─┼─> train_text_gate.py ─> model/gate_weights.json
trainingdata/splits/test.jsonl  ─┘                      ─> model/gate_ngrams.bin
                                                       ─> model/eval_report.json
                                                                 │
                                                                 v
                                                shared/composeResources/files/
                                                (copied into the app bundle)
```

## 2. Inputs

| Split | Rows | Positives | Negatives | Use |
|---|---:|---:|---:|---|
| `train.jsonl` | 28,000 | 14,000 | 14,000 | Fit weights |
| `val.jsonl` | 6,000 | 3,000 | 3,000 | Prior correction, calibration, threshold |
| `test.jsonl` | 6,000 | 3,000 | 3,000 | One-shot evaluation, never tuned on |

Fields consumed by training:

- `text`, `title` — flattened with the same title/body rule as the phone listener, then tokenised
- `label` / `is_transaction` — target
- `negative_type`, `template_id`, `difficulty`, `category`, `source_type` — family weighting and slice reporting only
- `amount_text` — amount-role labels (phase 2)

Do not train on `merchant_canonical`, `amount`, or `utr` as inputs. Real messages
have messy merchant strings; using the clean synthetic labels would inflate
results and teach nothing.

Splits are disjoint by positive template family and negative type (and by
merchant): train covers 17 positive families / 10 negative types, val 4 / 3,
test 6 / 4. Every split still has all 15 categories and at least 3 negative types.

## 3. Feature contract

The shipped text gate is regex-free: it runs the same tokenizer and hashed
n-grams in Python training and Kotlin runtime (`GateTokenizer` / `GateModel`).
Any drift is train/serve skew and silently degrades production.

| Input | Kotlin source | Python derivation |
|---|---|---|
| Flattened text | `TransactionNotificationListener` / `GateModel` | `title` + body with the real listener flattening rule (SMS sender title, Gmail `account · subject\nbody`, chat sender/group title) |
| Normalization | `GateTokenizer` | Unicode lowercase; every digit run -> `num`; `₹`, `Rs.`, `INR` -> `cur`; non `[a-z0-9@]` -> space |
| Tokens | `GateTokenizer.buckets` | Word unigrams, word bigrams, char 3–5 grams with `^`/`$` boundaries; 32-bit FNV-1a into `hash and (buckets - 1)` |
| 21 signal features | `GateSignal` order | Kept as neutral `1.0` likelihood ratios in `gate_weights.json` so they contribute `ln(1) = 0` and the runtime needs no regex layer |

The earlier regex-signal experiment (`train_gate.py`) is kept only as a
diagnostic/fixture reference. The shipped model is the n-gram model from
`train_text_gate.py`.

`source_type` and `package_name` are not hard allowlists. The dataset deliberately
reuses banks, UPI apps, senders, Gmail, and the SMS package across both classes,
including both classes in every split for Gmail and SMS rows.

## 4. Training procedure

### 4.1 Normalization and n-grams

One normalization function, implemented twice (Python and Kotlin) and parity-tested:

1. Unicode lowercase.
2. Replace every digit run with `num` (prevents memorizing amounts, UTRs, OTPs).
3. Replace `₹`, `Rs.`, `INR` with `cur`; keep `@` for VPA shape.
4. Replace any remaining non-alphanumeric character with a space, collapse spaces.
5. Tokens: word unigrams, word bigrams, char 3–5 grams with `^`/`$` boundary markers.
6. Hash each token with 32-bit FNV-1a, bucket = `hash and (buckets - 1)`; the
   shipped model uses `buckets = 262144` (`2^18`).

Hashing avoids a vocabulary file and keeps unknown tokens (new merchants, OCR
noise, Hinglish variants) usable at runtime.

### 4.2 Model

- Default estimator `nb`: smoothed log-odds `P(bucket|txn) / P(bucket|noise)`
  over hashed n-gram buckets, with an L2 logistic-regression alternative available
  via `--estimator lr`.
- Fit on `train.jsonl` with class balance 50/50 and **family-level weighting**
  (`1 / family_size`) so small hard families are not drowned out by large ones.
- Fit the logit temperature on `val` only; freeze before touching `test`.
- Prune to nonzero buckets after fitting and store sorted int16 fixed-point
  weights (`scale = 4096`). Current artifact: 19,624 entries, 117,752 bytes.

A shallow model is deliberate: it is explainable, fits in ~120 KB, and runs in
microseconds. Do not jump to a transformer; the pure-Kotlin constraint makes it a
deployment liability, and 40k synthetic rows do not justify it.

### 4.3 Prior correction

Dataset prior is 0.5, deployment prior is 0.2:

```
offset = ln(0.20 / 0.80) - ln(0.50 / 0.50)
       = ln(0.25)
       = -1.3863
```

The trainer stores `intercept = intercept_train + prior_logit` and
`bias_adjust = intercept_train`. Kotlin computes
`baseLogit = priorLogit + biasAdjust == intercept`, so the offset is applied
exactly once. Python evaluation/replay harnesses must use `weights["intercept"]`
directly; summing `intercept + bias_adjust` double-counts the prior.

At runtime, `ProbabilisticClassifier` starts from `Priors.P_TRANSACTION = 0.20`,
so the exported weights must be consistent with that prior.

### 4.4 Calibration

- Use a single scalar logit temperature fitted on `val` after the prior offset
  (current `temperature = 0.078288`); `calibration.kind` is `none` because the
  temperature is stored directly in the exported scoring path.
- Keep the existing per-signal `LikelihoodCalibrator` for online adaptation; the
  exported base weights are its starting point.
- `eval_report.json` reports Brier score and reliability/slice metrics.

### 4.5 Threshold

Choose the operating threshold on `val` at the target false-positive rate
(default: 1%). Freeze it, then evaluate once on `test`. Store it in
`gate_weights.json` as `threshold` (current: `0.9808176`).

Review-inbox routing keeps the existing rules: confidence < 0.85 or amount
≥ ₹10,000 goes to PENDING. The shipped policy bands are `p < 0.30` ignore,
`0.30 <= p < 0.65` ask, `0.65 <= p < 0.90` log-and-flag, `p >= 0.90` auto-log
(subject to the account/amount guards).

## 5. Evaluation

Report in `model/eval_report.json`:

| Metric | Purpose |
|---|---|
| PR-AUC, ROC-AUC | Ranking quality |
| Recall @ FPR 1% and 5% | Operating point |
| Precision at the frozen threshold | Review-inbox load |
| ECE, Brier | Calibration |
| Per-slice recall/precision | Find weak formats |

Slices:

- `source_type`: bank SMS, bank app, UPI, card, ATM, screenshot, forwarded, chat, social, email
- positive template slices: `card`, `chatpos`, `email_credit`, `hin`, `inv`, `ocr`, plus val/train slices
- `negative_type`: all 17, especially OTP, PROMO, FAILED_TXN, CHAT_SUMMARY, STATEMENT
- `difficulty`: easy, medium, hard, ocr
- `txn_type`: DEBIT, CREDIT
- amount buckets: `<100`, `100–999`, `1k–9.9k`, `10k–99.9k`, `100k+`

Observed metrics for the current committed model (`gate-text-2026.12.17`,
262144 buckets, no augmentation):

| Split | Recall @ threshold | FPR | ROC-AUC | PR-AUC | Recall @ 0.65 | Recall @ 0.90 | Negatives >= 0.30 |
|---|---:|---:|---:|---:|---:|---:|---:|
| val | 0.6983 | 0.0100 | 0.9727 | 0.9743 | 0.8850 | 0.8640 | 0.1200 |
| test | 0.4797 | 0.0000 | 0.9742 | 0.9739 | 0.8943 | 0.7240 | 0.1257 |

Per-slice test recall at `p >= 0.65`: `card` 0.8114, `chatpos` 0.8571,
`email_credit` 1.0000, `hin` 0.9483, `inv` 0.6064, `ocr` 1.0000. All test
negative types have `above_threshold = 0.0`; at the review band some noise remains
(test negatives `>= 0.30`: 0.1257, `>= 0.65`: 0.0793).

The synthetic test split is deliberately harder than train/val because whole
template families and negative types are held out. Do not treat the earlier
aspirational smoke gates (≥ 0.98 recall at ≤ 1% FPR) as met; they were written
before the leakage-free family split. The gate is a bootstrap prior for the real
replay harness, where user corrections and known noise are evaluated under the
fixed `intercept` scoring contract.

Real-device replay (`eval_real_device_logs.py`, default shipped artifacts):

- 4,998 exported device log rows (1,114 non-redacted; 3,884 redacted).
- All 19 user-confirmed correction texts pass at `p >= 0.30` (19/19) and
  `p >= 0.65` (19/19).
- Non-redacted rows: 1,092 IGNORE, 18 AUTO_LOG, 4 REVIEW; old positives now
  IGNORE 102, old IGNORED promoted to REVIEW 3 / AUTO_LOG 2.
- Known noise (BHIM promos, MyJio offers, Buy 1 Get 1, bigbasket promos, Gmail
  jobs/promos, WhatsApp media placeholders) is IGNORE.

These are smoke/diagnostic numbers. Synthetic data is easier than production. The
release decision must use a real holdout; do not lower the bar to make synthetic
numbers look good.

### Leakage rules

- `test.jsonl` is read once, at the end.
- No template, template family, negative type, or merchant crosses splits by
  construction (validated by `validate_dataset.py`).
- Never merge splits before final evaluation.
- Duplicate companions and repeated broadcast noise share `event_group_id`; keep
  them inside one split (already guaranteed by the generator).

## 6. Exports

| Artifact | Content | Committed |
|---|---|---|
| `model/gate_weights.json` | 21 neutral signal keys, intercept/bias, prior, threshold, token n-gram config, manifest hash, version | Yes |
| `model/gate_ngrams.bin` | Pruned sorted hashed n-gram weights, int16 fixed-point (`scale = 4096`) | Yes |
| `model/eval_report.json` | Metrics, slices, confusion matrix at threshold, manifest hash | Yes |
| `model/replay_evaluation_report.csv` | Fixed-scoring replay of exported real device logs | Yes |
| `model/amount_role.json` | Amount-role rules/weights (phase 2) | Yes |
| `combined.jsonl`, class files, `splits/` | Training input | No (gitignored) |

The JSON is the audit artifact; the binary is the runtime artifact. Both are
generated from the same fit and carry the same `model_version`.
`shared/src/commonMain/composeResources/files/gate_weights.json` and
`gate_ngrams.bin` must be byte-for-byte copies of the `trainingdata/model/`
artifacts after every retrain.

## 7. Amount-role selector (phase 2)

The gate answers "is this a transaction?". A second, tiny model answers "which
number is the amount?".

Candidate spans: every numeric span in the text, excluding:

- account/card tails (`XX1234`, `A/c ...1234`)
- UTR/RRN/reference IDs
- OTP codes
- dates and times
- phone numbers

Features per candidate: currency marker adjacency, distance to a payment verb,
`Avl Bal`/`limit`/`min due` context, `Ref`/`UTR` adjacency, comma grouping,
decimal presence, digit length, position in sentence.

Train on positive rows only: the span matching `amount_text` is positive, every
other candidate is negative. A decision list is enough to start; promote to
logistic regression only if error analysis demands it.

Reject or send to PENDING when the chosen span has confidence < 0.85, matching the
human-in-the-loop rule.

## 8. Reproduce

```powershell
# 1. Rebuild the dataset deterministically into trainingdata/
python -X utf8 trainingdata/generate_dataset.py --positives 20000 --negatives 20000 --seed 42 --out trainingdata

# 2. Validate before training (writes validate_report.json)
python -X utf8 trainingdata/validate_dataset.py --data trainingdata

# 3. Fit, calibrate, evaluate, export canonical artifacts
python -X utf8 trainingdata/train_text_gate.py --data trainingdata --out trainingdata/model --name default --buckets 262144

# 4. Ship byte-identical artifacts and replay real device logs
Copy-Item -Force trainingdata/model/gate_weights.json shared/src/commonMain/composeResources/files/gate_weights.json
Copy-Item -Force trainingdata/model/gate_ngrams.bin shared/src/commonMain/composeResources/files/gate_ngrams.bin
python -X utf8 trainingdata/eval_real_device_logs.py --out trainingdata/model/replay_evaluation_report.csv
```

Environment: Python 3.11+, `numpy`, `scipy`, `scikit-learn`. No GPU. No network
access required after install.

## 9. Non-goals

- Training a production category model. 15 synthetic categories and 19 real
  corrections are not enough; category quality comes from real corrections.
- Merchant canonicalization. Synthetic merchants are clean; real strings are not.
- Replacing the online token learner. It adapts per user; this pipeline only sets
  the base weights.
- Shipping any dataset file in the APK.

## 10. Risks

| Risk | Mitigation |
|---|---|
| Train/serve feature drift | Shared fixture (`fixtures/gate_smoke.jsonl`) + parity tests; trainer/loader share `GateTokenizer` spec |
| Synthetic overconfidence | Real holdout and replay before release; report family/negative-type slices |
| Prior mismatch | Single documented offset; replay harness asserts `intercept`/`bias_adjust` consistency and uses `intercept` once |
| Tokenizer drift | One spec, two implementations, golden parity set |
| Silent asset corruption | Version + manifest SHA-256 + n-gram SHA-256/checksum stored in weights JSON; verify shipped copies match |
