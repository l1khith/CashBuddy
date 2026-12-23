"""Deterministic formatting helpers for the CashBuddy synthetic dataset."""

from __future__ import annotations

import calendar
import math
import random
from datetime import datetime, timedelta

BASE_DATE = datetime(2026, 12, 16, 21, 0, 0)

AMOUNT_RANGES = {
    "Food & Dining": (49, 2500),
    "Transportation": (20, 3000),
    "Shopping": (99, 25000),
    "Bills & Utilities": (99, 5000),
    "Entertainment": (49, 2000),
    "Healthcare": (100, 20000),
    "Education": (499, 50000),
    "Housing": (1000, 60000),
    "Insurance": (199, 30000),
    "Investments": (100, 100000),
    "Salary": (15000, 200000),
    "Refund": (49, 25000),
    "Gift": (10, 5000),
    "Investment Returns": (100, 50000),
    "Uncategorized": (10, 20000),
}

# People pay mostly during the day and early evening. The thin night tail is
# deliberate: real notification streams still contain occasional 01:00 alerts,
# just not an equal share of the day.
HOUR_WEIGHTS = [
    2, 1, 1, 1, 1, 2,        # 00-05
    5, 9, 14, 18, 20, 19,    # 06-11
    16, 17, 18, 18, 17, 15,  # 12-17
    20, 21, 19, 14, 9, 5,    # 18-23
]


def group_indian(digits: str) -> str:
    """Group an integer digit string the Indian way: 1234567 -> 12,34,567."""
    if len(digits) <= 3:
        return digits
    head, tail = digits[:-3], digits[-3:]
    parts: list[str] = []
    while len(head) > 2:
        parts.insert(0, head[-2:])
        head = head[:-2]
    if head:
        parts.insert(0, head)
    return ",".join(parts + [tail])


def amount_to_text(rng: random.Random, amount: float) -> tuple[float, str]:
    """Return a normalized whole-rupee amount and the exact string to place in the text.

    Real Indian transaction alerts overwhelmingly use whole rupees, sometimes
    written as `Rs.70.00` or `₹180.0`. Random paise and hand-picked "spike"
    values teach the gate amount artefacts instead of transaction structure.
    """
    whole = int(round(float(amount)))
    roll = rng.random()
    if roll < 0.44:
        text = f"{group_indian(str(whole))}.00"
    elif roll < 0.54:
        text = f"{group_indian(str(whole))}.0"
    else:
        text = group_indian(str(whole))
    if rng.random() < 0.04:
        text = text.replace(",", "")
    return float(whole), text


def make_amount(rng: random.Random, category: str | None = None,
                bounds: tuple[float, float] | None = None) -> tuple[float, str]:
    lo, hi = bounds or AMOUNT_RANGES.get(category or "", (10, 50000))
    # Continuous log-uniform across the whole band, with no injected favourite
    # values and no extra low-band mass.
    amount = math.exp(rng.uniform(math.log(max(lo, 1.0)), math.log(max(hi, lo + 1.0))))
    return amount_to_text(rng, amount)


def make_datetime(rng: random.Random, days: int = 90) -> datetime:
    """Weighted timestamp: recent-ish days, month edges, daytime hours."""
    offset = int(rng.triangular(0, days, 0))
    dt = BASE_DATE - timedelta(days=offset)
    # Salary/rent/EMI traffic clusters around the start and end of a month.
    if rng.random() < 0.30:
        last_day = calendar.monthrange(dt.year, dt.month)[1]
        candidates = [1, 2, 3, max(1, last_day - 2), max(1, last_day - 1), last_day]
        candidate = rng.choice(candidates)
        if dt.year == BASE_DATE.year and dt.month == BASE_DATE.month and candidate > BASE_DATE.day:
            candidate = max(1, dt.day - rng.randint(1, 5))
        dt = dt.replace(day=min(candidate, last_day))
    hour = rng.choices(range(24), weights=HOUR_WEIGHTS, k=1)[0]
    minute = rng.randint(0, 59)
    second = rng.randint(0, 59)
    return dt.replace(hour=hour, minute=minute, second=second, microsecond=0)


def date_text(rng: random.Random, dt: datetime) -> str:
    pattern = rng.choice([
        "%d-%m-%y", "%d/%m/%Y", "%d %b %Y", "%d-%b-%y",
        "%d.%m.%Y", "%d %B %Y", "%d%b%y", "%d/%m/%y",
    ])
    return dt.strftime(pattern)


def time_text(rng: random.Random, dt: datetime) -> str:
    if rng.random() < 0.3:
        return dt.strftime("%I:%M %p").lstrip("0")
    return dt.strftime("%H:%M")


def long_datetime_text(rng: random.Random, dt: datetime) -> str:
    txt = dt.strftime("%d %b %Y, %I:%M %p").replace("AM", "am").replace("PM", "pm")
    return txt.lstrip("0")


def month_text(rng: random.Random, dt: datetime) -> str:
    return dt.strftime("%B %Y") if rng.random() < 0.5 else dt.strftime("%b %Y")


def make_acct(rng: random.Random) -> str:
    return f"{rng.randint(1000, 9999):04d}"


def make_utr(rng: random.Random) -> str:
    return str(rng.randint(10**11, 10**12 - 1))


def make_otp(rng: random.Random) -> str:
    return f"{rng.randint(0, 999999):06d}"


def make_safe_phone(rng: random.Random) -> str:
    # Reserved-for-fiction style tail only. Never a real subscriber number.
    return str(rng.randint(100000, 999999))


def make_vpa(rng: random.Random, merchant_name: str) -> str:
    slug = "".join(ch for ch in merchant_name.lower() if ch.isalnum())[:14] or "merchant"
    handle = rng.choice([
        "@okaxis", "@okhdfcbank", "@okicici", "@oksbi", "@ybl",
        "@paytm", "@upi", "@axl", "@ibl", "@airtel",
    ])
    if rng.random() < 0.35:
        slug = f"{slug}{rng.randint(1, 99)}"
    return f"{slug}{handle}"
