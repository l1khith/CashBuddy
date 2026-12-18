"""Validate the generated CashBuddy synthetic dataset."""

from __future__ import annotations

import argparse
import calendar
import hashlib
import json
import re
import sys
from collections import Counter, defaultdict
from datetime import datetime, timezone
from pathlib import Path

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))

from templates_neg import NEGATIVE_TEMPLATES  # noqa: E402
from templates_pos import POSITIVE_TEMPLATES  # noqa: E402
from vocab import (  # noqa: E402
    ALL_CATEGORIES, BANKS, GMAIL_ACCOUNTS, GMAIL_PACKAGE, INCOME_CATEGORIES,
    MERCHANT_APPS, SMS_PACKAGE, UPI_APPS, WALLET_APPS, WHATSAPP_PACKAGE,
)

NEG_TYPES = {
    "PROMO", "BANK_PROMO", "OTP", "BALANCE_ONLY", "STATEMENT", "CREDIT_SCORE",
    "CHAT_SUMMARY", "SOCIAL", "NEWS_JOB", "GENERIC", "ORDER_STATUS",
    "FAILED_TXN", "PENDING_TXN", "REVERSED", "COLLECT_REQUEST", "MANDATE",
    "REWARD",
}
SOURCE_TYPES = {
    "BANK_SMS", "BANK_APP", "CARD_ALERT", "ATM", "UPI_APP", "WALLET",
    "SCREENSHOT", "MESSAGING_FORWARD", "MESSAGING", "APP_NOTIFICATION",
    "EMAIL",
}
BROADCAST_NEG_TYPES = {
    "PROMO", "BANK_PROMO", "SOCIAL", "NEWS_JOB", "GENERIC", "REWARD",
}
SPIKE_VALUES = {5000.0, 4999.0, 9999.0, 10000.0, 10001.0, 25000.0, 100000.0}
DLT_SENDER = re.compile(r"^[A-Z]{2}-[A-Z0-9]{4,9}(-[A-Z])?$")
REALISTIC_AMOUNT_TEXT = re.compile(r"^\d[\d,]*(?:\.0|\.00)?$")
POS_FAMILY_BY_TID = {t["tid"]: t["family"] for t in POSITIVE_TEMPLATES}
MIN_TEMPLATES_PER_SLICE = 3
MIN_ROWS_PER_SLICE = 100


def load(path: Path) -> list[dict]:
    rows = []
    with path.open(encoding="utf-8") as fh:
        for line in fh:
            line = line.strip()
            if line:
                rows.append(json.loads(line))
    return rows


def number(text: str) -> float:
    return float(text.replace(",", "").replace("/-", "").strip())


def validate(data: Path) -> dict:
    checks: list[dict] = []

    def check(name: str, ok: bool, detail: str = "") -> None:
        checks.append({"check": name, "ok": bool(ok), "detail": detail})

    manifest_path = data / "manifest.json"
    check("manifest_exists", manifest_path.exists(), str(manifest_path))
    manifest = json.loads(manifest_path.read_text(encoding="utf-8"))

    combined = load(data / "combined.jsonl")
    positives = load(data / "positive_bank_transactions.jsonl")
    negatives = load(data / "negative_false_flags.jsonl")
    splits = {s: load(data / "splits" / f"{s}.jsonl") for s in ("train", "val", "test")}

    check("combined_count", len(combined) == manifest["counts"]["total"],
          f"{len(combined)} vs {manifest['counts']['total']}")
    check("positive_count", len(positives) == manifest["counts"]["positives"],
          f"{len(positives)} vs {manifest['counts']['positives']}")
    check("negative_count", len(negatives) == manifest["counts"]["negatives"],
          f"{len(negatives)} vs {manifest['counts']['negatives']}")
    check("split_count_sum", sum(len(v) for v in splits.values()) == len(combined),
          f"{sum(len(v) for v in splits.values())} vs {len(combined)}")

    all_ids = [r["id"] for r in combined]
    check("ids_unique", len(all_ids) == len(set(all_ids)),
          f"{len(all_ids) - len(set(all_ids))} duplicates")

    pos = [r for r in combined if r["is_transaction"]]
    neg = [r for r in combined if not r["is_transaction"]]
    check("label_matches_flag",
          all((r["label"] == "TRANSACTION") == r["is_transaction"] for r in combined))

    bad_amount = [
        r for r in pos
        if r["amount"] is None or not r["amount_text"]
        or r["amount_text"] not in r["text"]
        or abs(number(r["amount_text"]) - float(r["amount"])) > 0.011
    ]
    check("positive_amount_verbatim", not bad_amount,
          f"{len(bad_amount)} bad rows; e.g. {bad_amount[:2]}")

    check("positive_amount_positive", all(float(r["amount"]) > 0 for r in pos))
    check("positive_status", all(r["status"] == "SUCCESS" for r in pos))
    check("positive_txn_type",
          all(r["txn_type"] in ("DEBIT", "CREDIT") for r in pos))
    check("positive_category_valid",
          all(r["category"] in ALL_CATEGORIES for r in pos),
          str(Counter(r["category"] for r in pos)))
    check("income_category_credit",
          all((r["category"] in INCOME_CATEGORIES) == (r["txn_type"] == "CREDIT")
              for r in pos))

    check("negative_amount_null", all(r["amount"] is None for r in neg))
    check("negative_amount_text_null", all(r["amount_text"] is None for r in neg))
    check("negative_category_null", all(r["category"] is None for r in neg))
    check("negative_type_valid",
          all(r["negative_type"] in NEG_TYPES for r in neg),
          str(Counter(r["negative_type"] for r in neg)))
    check("negative_financial_present",
          all(r["is_financial_event"] for r in neg
              if r["negative_type"] in
              {"FAILED_TXN", "PENDING_TXN", "REVERSED",
               "COLLECT_REQUEST", "MANDATE"}))

    texts = [r["text"] for r in combined]
    check("texts_non_empty", all(t.strip() for t in texts))
    split_texts = {s: {r["text"] for r in rows} for s, rows in splits.items()}
    cross = ((split_texts["train"] & split_texts["val"])
             | (split_texts["train"] & split_texts["test"])
             | (split_texts["val"] & split_texts["test"]))
    check("no_text_leak_across_splits", not cross,
          f"{len(cross)} shared texts")

    train_merchants = {r["merchant_id"] for r in splits["train"] if r["merchant_id"]}
    test_merchants = {r["merchant_id"] for r in splits["test"] if r["merchant_id"]}
    val_merchants = {r["merchant_id"] for r in splits["val"] if r["merchant_id"]}
    check("merchant_train_test_disjoint", not (train_merchants & test_merchants),
          f"{len(train_merchants & test_merchants)} collisions")
    check("merchant_val_test_disjoint", not (val_merchants & test_merchants),
          f"{len(val_merchants & test_merchants)} collisions")

    train_templates = {r["template_id"] for r in splits["train"]}
    test_templates = {r["template_id"] for r in splits["test"]}
    val_templates = {r["template_id"] for r in splits["val"]}
    check("template_train_test_disjoint", not (train_templates & test_templates),
          f"{len(train_templates & test_templates)} collisions")
    check("template_val_test_disjoint", not (val_templates & test_templates),
          f"{len(val_templates & test_templates)} collisions")

    # --- Group-level split holdout: no family / negative type / template leaks ---
    template_splits: dict[str, set[str]] = defaultdict(set)
    pos_family_splits: dict[str, set[str]] = defaultdict(set)
    neg_type_splits: dict[str, set[str]] = defaultdict(set)
    pos_slice_splits: dict[str, set[str]] = defaultdict(set)
    for split, rows in splits.items():
        for r in rows:
            template_splits[r["template_id"]].add(split)
            if r["is_transaction"]:
                family = POS_FAMILY_BY_TID.get(r["template_id"])
                if family:
                    pos_family_splits[family].add(split)
                pos_slice_splits[r["template_id"].rsplit("_", 1)[0]].add(split)
            else:
                neg_type_splits[r["negative_type"]].add(split)

    shared_templates = sorted(t for t, ss in template_splits.items() if len(ss) > 1)
    check("all_template_ids_split_disjoint", not shared_templates,
          f"{len(shared_templates)} templates cross splits: {shared_templates[:8]}")
    leaked_families = sorted(f for f, ss in pos_family_splits.items() if len(ss) > 1)
    check("positive_family_split_disjoint", not leaked_families,
          f"{len(leaked_families)} positive families cross splits: {leaked_families[:8]}")
    leaked_slices = sorted(p for p, ss in pos_slice_splits.items() if len(ss) > 1)
    check("positive_slice_split_disjoint", not leaked_slices,
          f"{len(leaked_slices)} positive slices cross splits: {leaked_slices[:8]}")
    leaked_types = sorted(t for t, ss in neg_type_splits.items() if len(ss) > 1)
    check("negative_type_split_disjoint", not leaked_types,
          f"{len(leaked_types)} negative types cross splits: {leaked_types[:8]}")

    for split, rows in splits.items():
        cats = {r["category"] for r in rows if r["category"]}
        check(f"category_coverage_{split}", cats == set(ALL_CATEGORIES),
              f"missing={sorted(set(ALL_CATEGORIES) - cats)}")
        ntypes = {r["negative_type"] for r in rows if r["negative_type"]}
        check(f"negative_type_presence_{split}", len(ntypes) >= 3,
              f"{len(ntypes)} negative types: {sorted(ntypes)}")

    all_ntypes = {r["negative_type"] for r in neg}
    check("negative_type_coverage_all", all_ntypes == NEG_TYPES,
          f"missing={sorted(NEG_TYPES - all_ntypes)}")

    # Minimum slice sizes: every slice in its split has >=3 templates and >=100 rows.
    slice_failures: list[str] = []
    for split, rows in splits.items():
        pos_groups: dict[str, list[dict]] = defaultdict(list)
        neg_groups: dict[str, list[dict]] = defaultdict(list)
        for r in rows:
            if r["is_transaction"]:
                pos_groups[r["template_id"].rsplit("_", 1)[0]].append(r)
            else:
                neg_groups[r["negative_type"]].append(r)
        for prefix, items in sorted(pos_groups.items()):
            n_tpl = len({r["template_id"] for r in items})
            if n_tpl < MIN_TEMPLATES_PER_SLICE or len(items) < MIN_ROWS_PER_SLICE:
                slice_failures.append(
                    f"{split}/pos:{prefix} rows={len(items)} templates={n_tpl}")
        for ntype, items in sorted(neg_groups.items()):
            n_tpl = len({r["template_id"] for r in items})
            if n_tpl < MIN_TEMPLATES_PER_SLICE or len(items) < MIN_ROWS_PER_SLICE:
                slice_failures.append(
                    f"{split}/neg:{ntype} rows={len(items)} templates={n_tpl}")
    check("slice_minimums", not slice_failures,
          f"{len(slice_failures)} below minimum: {slice_failures[:8]}")

    check("source_type_valid",
          all(r["source_type"] in SOURCE_TYPES for r in combined),
          str(Counter(r["source_type"] for r in combined)))
    check("currency_inr", all(r["currency"] == "INR" for r in combined))

    # --- Source / package class mix and notification-shape realism --------------
    source_labels: dict[str, set[str]] = defaultdict(set)
    for r in combined:
        source_labels[r["source_type"]].add(r["label"])
    mixed_sources = sorted(st for st in SOURCE_TYPES
                           if source_labels.get(st) != {"TRANSACTION", "NOT_TRANSACTION"})
    check("source_types_mixed_class", not mixed_sources,
          f"one-class or missing sources: {mixed_sources}; "
          f"{ {st: sorted(v) for st, v in source_labels.items()} }")

    major_packages = {GMAIL_PACKAGE, SMS_PACKAGE, WHATSAPP_PACKAGE}
    major_packages.update(app.package for app in MERCHANT_APPS)
    major_packages.update(app.package for app in UPI_APPS)
    major_packages.update(app.package for app in WALLET_APPS)
    pkg_labels: dict[str, set[str]] = defaultdict(set)
    for r in combined:
        pkg_labels[r["package_name"]].add(r["label"])
    one_class_pkgs = sorted(p for p in major_packages
                            if pkg_labels.get(p) != {"TRANSACTION", "NOT_TRANSACTION"})
    check("major_package_class_mix", not one_class_pkgs,
          f"{len(one_class_pkgs)} major packages one-class: "
          f"{[(p, sorted(pkg_labels.get(p, set()))) for p in one_class_pkgs[:8]]}")

    for split, rows in splits.items():
        gmail_labels = {r["label"] for r in rows if r["package_name"] == GMAIL_PACKAGE}
        check(f"gmail_both_classes_{split}",
              gmail_labels == {"TRANSACTION", "NOT_TRANSACTION"},
              f"labels={sorted(gmail_labels)}")
        sms_labels = {r["label"] for r in rows if r["package_name"] == SMS_PACKAGE}
        check(f"sms_package_both_classes_{split}",
              sms_labels == {"TRANSACTION", "NOT_TRANSACTION"},
              f"labels={sorted(sms_labels)}")

    bank_packages = {b.package for b in BANKS}
    upi_packages = {a.package for a in UPI_APPS}
    wallet_packages = {a.package for a in WALLET_APPS}
    shape_errors: list[str] = []
    for r in combined:
        st = r["source_type"]
        pkg = r["package_name"]
        sid = r["sender_id"]
        title = r["title"]
        if st in {"BANK_SMS", "CARD_ALERT", "ATM"}:
            if (pkg != SMS_PACKAGE or not sid
                    or not DLT_SENDER.match(sid) or title != sid):
                shape_errors.append(f"{r['id']} {st} pkg={pkg} sid={sid} title={title!r}")
        elif st == "EMAIL":
            if (pkg != GMAIL_PACKAGE or not title or title == "Gmail"
                    or " · " not in title
                    or not any(title.startswith(acct + " · ") for acct in GMAIL_ACCOUNTS)):
                shape_errors.append(f"{r['id']} EMAIL pkg={pkg} title={title!r}")
        elif st == "BANK_APP":
            if pkg not in bank_packages or sid is not None or not title:
                shape_errors.append(f"{r['id']} BANK_APP pkg={pkg} sid={sid} title={title!r}")
        elif st == "UPI_APP":
            if pkg not in upi_packages or not title:
                shape_errors.append(f"{r['id']} UPI_APP pkg={pkg} title={title!r}")
        elif st == "WALLET":
            if pkg not in wallet_packages or not title:
                shape_errors.append(f"{r['id']} WALLET pkg={pkg} title={title!r}")
        elif st == "SCREENSHOT":
            if pkg not in upi_packages or title is not None:
                shape_errors.append(f"{r['id']} SCREENSHOT pkg={pkg} title={title!r}")
        elif st in {"MESSAGING", "MESSAGING_FORWARD"}:
            if pkg != WHATSAPP_PACKAGE or not title or title in ("Gmail", "WhatsApp"):
                shape_errors.append(f"{r['id']} {st} pkg={pkg} title={title!r}")
        elif st == "APP_NOTIFICATION":
            if not pkg or not title:
                shape_errors.append(f"{r['id']} APP_NOTIFICATION pkg={pkg} title={title!r}")
    check("source_package_sender_shape", not shape_errors,
          f"{len(shape_errors)} bad rows; e.g. {shape_errors[:3]}")
    gmail_title_rows = [r["id"] for r in combined if r["title"] == "Gmail"]
    check("no_artificial_gmail_title", not gmail_title_rows,
          f"{len(gmail_title_rows)} rows use title='Gmail'")

    # --- Amount realism ----------------------------------------------------------
    spike_rows = [r for r in pos if float(r["amount"]) in SPIKE_VALUES]
    spike_share = len(spike_rows) / max(1, len(pos))
    check("amount_no_forced_spikes", spike_share <= 0.02,
          f"{len(spike_rows)} positives ({spike_share:.4f}) at favourite spike values")
    non_whole = [r for r in pos
                 if abs(float(r["amount"]) - round(float(r["amount"]))) > 1e-9]
    check("amounts_whole_rupees", not non_whole,
          f"{len(non_whole)} positives have non-whole-rupee amounts")
    bad_paise = [r["id"] for r in pos
                 if not REALISTIC_AMOUNT_TEXT.match(str(r["amount_text"]))]
    check("amount_format_realistic", not bad_paise,
          f"{len(bad_paise)} amount texts have unrequested paise")

    # --- Repeated broadcast noise with event_group_id ----------------------------
    neg_text_counts = Counter(r["text"] for r in neg)
    repeated_noise_rows = [r for r in neg
                           if neg_text_counts[r["text"]] > 1
                           and r["negative_type"] in BROADCAST_NEG_TYPES]
    check("repeated_broadcast_noise", len(repeated_noise_rows) >= 50,
          f"{len(repeated_noise_rows)} repeated broadcast noise rows")
    id_to_row = {r["id"]: r for r in combined}
    bad_dup_text = [
        r["id"] for r in neg
        if r["duplicate_of"]
        and (id_to_row.get(r["duplicate_of"]) is None
             or id_to_row[r["duplicate_of"]]["text"] != r["text"])
    ]
    check("noise_duplicate_text_matches", not bad_dup_text,
          f"{len(bad_dup_text)} negative duplicate rows with mismatched text")

    # --- Timestamp distribution --------------------------------------------------
    hours: Counter[int] = Counter()
    edge_rows = 0
    for r in combined:
        dt = datetime.fromtimestamp(r["timestamp_ms"] / 1000, tz=timezone.utc)
        hours[dt.hour] += 1
        last_day = calendar.monthrange(dt.year, dt.month)[1]
        if dt.day <= 3 or dt.day >= last_day - 2:
            edge_rows += 1
    total_rows = max(1, len(combined))
    night_share = sum(hours[h] for h in range(0, 6)) / total_rows
    day_share = sum(hours[h] for h in range(6, 24)) / total_rows
    edge_share = edge_rows / total_rows
    check("timestamp_daytime_weighted",
          night_share < 0.15 and day_share > 0.85,
          f"night(00-05)={night_share:.4f} day(06-23)={day_share:.4f}")
    check("timestamp_month_edge_weighted", edge_share > 0.05,
          f"edge-days share={edge_share:.4f}")

    # The app listens to notification banners, not bank SMS. A model trained only on
    # "A/c XX1234 ... Ref 987654321012" learns that a real payment must carry a reference,
    # which is exactly the failure this check guards against.
    bare_receipts = [
        r for r in pos
        if r["account_last4"] is None and r["utr"] is None
    ]
    bare_sources = Counter(r["source_type"] for r in bare_receipts)
    check("reference_free_positives", len(bare_receipts) >= 1000,
          f"{len(bare_receipts)} positives with neither account nor UTR; {dict(bare_sources)}")
    check("app_notification_positives",
          sum(1 for r in pos if r["source_type"] == "APP_NOTIFICATION") >= 500,
          str(Counter(r["source_type"] for r in pos)))
    for split, rows in splits.items():
        bare = [r for r in rows
                if r["is_transaction"] and r["account_last4"] is None
                and r["utr"] is None]
        check(f"reference_free_positives_{split}", len(bare) >= 150,
              f"{len(bare)} reference-free positives")

    bad_dups = []
    for r in combined:
        if r["duplicate_of"]:
            main = id_to_row.get(r["duplicate_of"])
            if (main is None or main["event_group_id"] != r["event_group_id"]
                    or main["split"] != r["split"]
                    or main["merchant_id"] != r["merchant_id"]):
                bad_dups.append(r["id"])
    check("duplicate_links_valid", not bad_dups, f"{len(bad_dups)} bad links")

    dup_groups = defaultdict(list)
    for r in combined:
        if r["event_group_id"]:
            dup_groups[r["event_group_id"]].append(r)
    check("duplicate_groups_sane",
          all(len(v) >= 2 for v in dup_groups.values()),
          f"{sum(1 for v in dup_groups.values() if len(v) < 2)} singleton groups")

    amounts = [float(r["amount"]) for r in pos]
    buckets = Counter()
    for a in amounts:
        if a < 100:
            buckets["<100"] += 1
        elif a < 1000:
            buckets["100-999"] += 1
        elif a < 10000:
            buckets["1k-9.9k"] += 1
        elif a < 100000:
            buckets["10k-99.9k"] += 1
        else:
            buckets["100k+"] += 1
    check("amount_bucket_coverage", set(buckets) ==
          {"<100", "100-999", "1k-9.9k", "10k-99.9k", "100k+"}, str(buckets))
    check("credit_share", sum(1 for r in pos if r["txn_type"] == "CREDIT") > 0,
          str(Counter(r["txn_type"] for r in pos)))

    file_hashes_ok = True
    hash_detail = []
    for name, info in manifest["files"].items():
        path = data / name
        if not path.exists():
            file_hashes_ok = False
            hash_detail.append(f"missing {name}")
            continue
        digest = hashlib.sha256(path.read_bytes()).hexdigest()
        if digest != info["sha256"]:
            file_hashes_ok = False
            hash_detail.append(f"hash mismatch {name}")
    check("file_hashes", file_hashes_ok, "; ".join(hash_detail))

    failed = [c for c in checks if not c["ok"]]
    report = {
        "passed": not failed,
        "checks": checks,
        "stats": {
            "rows": len(combined),
            "positives": len(pos),
            "negatives": len(neg),
            "unique_texts": len(set(texts)),
            "by_split": {s: len(v) for s, v in splits.items()},
            "amount_buckets": dict(buckets),
            "categories": dict(sorted(Counter(r["category"] for r in pos).items())),
            "negative_types": dict(sorted(Counter(r["negative_type"] for r in neg).items())),
            "sources": dict(sorted(Counter(r["source_type"] for r in combined).items())),
            "mixed_sources": {st: sorted(v) for st, v in sorted(source_labels.items())},
            "timestamp_night_share": round(night_share, 4),
            "timestamp_edge_share": round(edge_share, 4),
        },
    }
    (data / "validate_report.json").write_text(
        json.dumps(report, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")
    return report


def main() -> None:
    parser = argparse.ArgumentParser()
    parser.add_argument("--data", type=Path, default=HERE)
    args = parser.parse_args()
    report = validate(args.data)
    for check in report["checks"]:
        mark = "PASS" if check["ok"] else "FAIL"
        line = f"[{mark}] {check['check']}"
        if not check["ok"] and check["detail"]:
            line += f" :: {check['detail']}"
        print(line)
    print(json.dumps(report["stats"], indent=2))
    raise SystemExit(0 if report["passed"] else 1)


if __name__ == "__main__":
    main()
