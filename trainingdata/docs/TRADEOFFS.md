# Gate — Trade-offs

Pros and cons behind the choices in
[TRAINING_PIPELINE.md](TRAINING_PIPELINE.md) and
[RUNTIME_INTEGRATION.md](RUNTIME_INTEGRATION.md).

Each section ends with the decision actually taken, so this doubles as a decision
log. Revisit a decision only when its stated cons become the bottleneck.

---

## 1. Where training runs

| Option | Pros | Cons |
|---|---|---|
| **Laptop (chosen)** | Private by default; no upload; fits in seconds; reproducible script; no quota; same machine as the repo | Manual Python env; no GPU for experiments; results exist only where committed |
| Colab | Zero setup; free GPU; easy sharing; good for transformer experiments | Data leaves the machine (fine for synthetic, not for real corrections); session limits; notebook drift; overkill for a linear model; builds a bad habit |
| On-phone | Ultimate privacy; can personalize from real corrections; no release needed for updates | Dataset must reach the device (100 MB or slow collection); battery/thermal cost; no eval harness; hard to debug; training code widens the audit surface; non-reproducible user reports; risk of corrupting the shipped model |

**Decision:** train on the laptop. Keep the existing on-device token learner for
per-user adaptation; do not batch-train the base model on the phone.

---

## 2. Model family

| Option | Pros | Cons |
|---|---|---|
| **Smoothed NB log-odds + hashed n-grams (chosen)** | ~120 KB; microseconds; pure Kotlin; easy parity tests; rare decisive words keep their weight; generalises better than LR on unseen templates | No token order or long context; limited feature interactions; hash collisions; temperature fit needed for calibration; weaker on very unusual phrasing |
| Linear LR + hashed n-grams | Comparable size/latency; calibrated inside training distribution | Shrinks rare tokens; lost to NB on held-out template families in experiments |
| Gradient-boosted trees | Learns interactions; strong on tabular features | More code to run in Kotlin; larger artifact; harder calibration; overkill for 18 signals |
| Small transformer | Less feature engineering; strong text accuracy | 20–60 MB; 10–50 ms inference; needs ONNX/TFLite/JNI, breaking the pure-Kotlin rule; battery and cold-start cost; hard to explain; 40k synthetic rows do not justify it |
| Rules only | Transparent; no training; trivial to patch | Brittle and combinatorial; no evidence weighting; no calibrated probability; maintenance grows with every new format |

**Decision:** smoothed NB over hashed n-grams (`train_text_gate.py --estimator nb`)
is the default. Rules stay only for hard policy guards and the amount-role
selector; the 21 signal keys are exported neutral (`1.0`). A transformer is
reconsidered only if real data shows the shallow model is the bottleneck *and*
the no-JNI constraint changes.

---

## 3. 21 signals vs adding n-grams

| Option | Pros | Cons |
|---|---|---|
| 21 handcrafted signals only | < 1 KB; < 10 µs; every contribution explainable; no tokenizer parity risk; simplest fallback | Limited vocabulary coverage; weaker on unseen merchant and promo wording; regex wording bugs |
| **+ pruned hashed n-grams (chosen)** | Learns vocabulary and verbs directly from text; generalizes to unseen templates; ~118 KB and sub-millisecond; regex-free | Hash collisions; two tokenizers to keep in parity; can overfit synthetic phrasing; less explainable; one more file that can fail to load |

**Decision:** ship the regex-free hashed n-gram text gate with neutral 21 signal
keys. The old regex-signal model (`train_gate.py`) is kept only for diagnostics and
fixture parity, not for production weights.

---

## 4. Artifact format

| Option | Pros | Cons |
|---|---|---|
| **JSON for the 18 signals (chosen)** | Diffable; auditable; easy versioning; human review | Parse cost (negligible here); larger than binary for many weights; needs schema validation |
| Binary for n-grams (chosen) | Compact; memory-mappable; zero-copy; fast | Opaque; endianness and alignment pitfalls; harder code review; needs checksum and versioning; `noCompress` required |
| Kotlin codegen | No I/O, no parse; compile-time constants; R8-friendly | Rebuild to change weights; huge source files at 20k weights; merge conflicts; slower builds |

**Decision:** JSON for the small weight set, binary for the pruned n-gram table.
Codegen only if the JSON loader proves annoying for 18 values.

---

## 5. Dense vs pruned n-grams

| Option | Pros | Cons |
|---|---|---|
| Dense 2^18 table | Simple indexing; no sorted search | 256 KB+ (1 MB at float32); most weights are near zero; larger download for no accuracy gain |
| **Pruned sparse (chosen)** | 117,752 B for 19,624 entries (262,144 bucket space); better cache behavior; same accuracy | Needs sorted keys or a map; slightly more loader code |

**Decision:** prune to nonzero buckets, sort by bucket, int16 fixed-point
(`scale = 4096`).

---

## 6. Loading strategy

| Option | Pros | Cons |
|---|---|---|
| **Eager, background (chosen)** | No first-notification latency; predictable memory; simple failure handling | 1–3 ms of startup work; small permanent memory hold |
| Lazy on first notification | Zero startup cost | First notification pays I/O; jank risk on the hot path; concurrency complexity |
| Memory-mapped | Zero-copy; low memory; fast random access | Requires an uncompressed asset; platform quirks; buffer lifetime care; harder tests |

**Decision:** load eagerly on `Dispatchers.Default`; memory-map when the asset is
uncompressed, otherwise read into a buffer.

---

## 7. Calibration

| Option | Pros | Cons |
|---|---|---|
| None | Simplest; no extra parameters | Raw NB log-odds are not calibrated probabilities; threshold is arbitrary |
| **Scalar logit temperature (chosen)** | One parameter; stable on 6k validation rows; monotonic; trivial to deploy | Single global scale cannot correct family-specific miscalibration |
| Platt / isotonic | More flexible; better ECE with enough data | Platt adds shape assumptions; isotonic overfits small validation sets and is a step function |
| Online blending (existing) | Adapts per user; already implemented | Noisy early; needs the 50-observation gate; can drift if feedback is biased |

**Decision:** fit a scalar logit temperature on validation after the prior offset
(current: 0.078288); keep the existing online blending on top with its
significance and clamp rules.

---

## 8. Data source

| Option | Pros | Cons |
|---|---|---|
| **Synthetic (chosen for cold start)** | 40k rows in seconds; controlled coverage; no PII; deterministic; deliberate hard negatives | Template bias; clean labels; not the real distribution; optimistic metrics; misses real merchant strings and carrier quirks |
| Real only | True distribution; real failure modes | Only a handful of corrections today; export friction; imbalance; labeling cost |
| Hybrid | Pretrain on synthetic, fine-tune on real | Domain shift; weighting decisions; more complex evaluation |

**Decision:** synthetic bootstraps the base weights; real exported corrections own
the final threshold and release decision.

---

## 9. Split strategy

| Option | Pros | Cons |
|---|---|---|
| **By template family / negative type + merchant (chosen)** | No template-family or negative-type leakage; honest generalization; measures format transfer; every slice still has >=3 templates / >=100 rows | Test formats are unseen, so scores look lower; small per-family counts in val/test; families still share some surface wording |
| By individual template + merchant | More rows per slice; simpler | Near-identical variants of the same family can leak wording across splits; metrics inflate |
| Random rows | More data per split; simplest | Duplicate templates and broadcasts leak; metrics inflate; false confidence in production |

**Decision:** split by positive template family, negative type, and merchant; accept
conservative numbers. The validator proves no text, template, family, negative type,
or merchant crosses train/test, and that Gmail/SMS packages have both classes in
every split.

---

## 10. Prior handling

| Option | Pros | Cons |
|---|---|---|
| **50/50 fit + intercept offset (chosen)** | Stable fitting; one explicit deployment prior; easy to retarget | Offset must be applied exactly once; validation must be reweighted; easy to double-correct |
| Reweighted training | Directly targets the deployment distribution | Lower effective sample size; unstable intercept; harder run comparison |

**Decision:** fit unweighted, apply `ln(0.20/0.80) = -1.3863` once, verify on
reweighted validation.

---

## 11. Batch vs online learning

| Option | Pros | Cons |
|---|---|---|
| **Batch base weights (chosen)** | Globally evaluated; stable; reproducible; explainable | Stale until the next release; no personalization |
| Online only | Adapts immediately per user; no release | Noisy; drift risk; no global evaluation; cold start is weak |
| **Both, separated (chosen)** | Stable base plus personal adaptation | Two systems to reason about; feedback quality matters |

**Decision:** frozen base weights plus the existing gated online token learner.
Never let online feedback rewrite the base model.

---

## 12. Cost summary

| Choice | Benefit | Price paid |
|---|---|---|
| Laptop training | Privacy, speed, reproducibility | Manual env; no GPU experiments |
| Smoothed NB text model | Size, latency, regex-free generalization | No feature interactions; temperature fit; weaker on complex text |
| Pruned n-grams (262k space) | Vocabulary generalization in ~118 KB | Tokenizer parity maintenance; hash collisions |
| JSON + binary split | Auditability where it matters | Two formats and two loaders |
| Family/negative-type split | Honest metrics | Lower headline numbers; harder held-out test slices |
| Synthetic cold start | Fast, safe bootstrap | Optimistic metrics; real holdout still required |

The recurring theme: every accuracy upgrade costs either size, latency, or
maintenance. Spend that budget only when evaluation proves it pays.
