"""Negative templates: false flags and ordinary notifications."""

from __future__ import annotations

from vocab import EXPENSE_CATEGORIES, TELECOM_APPS

TEMPLATE_VERSION = "neg-v1"

NEGATIVE_TEMPLATES: list[dict] = []


def N(tid: str, source: str, fmt: str, *, negative_type: str,
      status: str | None = None, fin: bool = False,
      cats: tuple[str, ...] = EXPENSE_CATEGORIES,
      merchant_kind: str = "merchant", difficulty: str = "hard",
      txn: str | None = None, promo: bool = False,
      bounds: tuple[float, float] | None = None,
      title: str | None = None, style: str = "upper", apps: tuple = ()) -> None:
    NEGATIVE_TEMPLATES.append(dict(
        tid=tid, source=source, fmt=fmt, negative_type=negative_type,
        status=status, is_financial_event=fin, cats=tuple(cats),
        merchant_kind=merchant_kind, difficulty=difficulty, txn=txn,
        is_promo=promo, bounds=bounds, title=title, style=style,
        apps=tuple(apps),
    ))


# --- OTP (contains an amount, must never create a transaction) ----------------
N("otp_01", "bank_sms",
  "{bank}: {otp} is your OTP for txn of Rs.{amt} at {merchant}. "
  "Do not share with anyone. Valid for {mins} mins.", negative_type="OTP",
  txn="DEBIT", difficulty="hard")
N("otp_02", "bank_sms",
  "{otp} is your {bank} OTP for login. Valid for {mins} minutes. Do not share.",
  negative_type="OTP", difficulty="medium")
N("otp_03", "bank_sms",
  "{bank}: Use OTP {otp} to complete payment of Rs.{amt} to {merchant}. "
  "Valid {mins} mins.", negative_type="OTP", txn="DEBIT")
N("otp_04", "bank_sms",
  "Your OTP for {bank} Credit Card XX{acct} txn of INR {amt} at {merchant} "
  "is {otp}. Expires in {mins} mins.", negative_type="OTP", txn="DEBIT")
N("otp_05", "bank_sms",
  "{bank}: OTP {otp} for adding beneficiary. Amount limit Rs.{amt}. "
  "Never share OTP.", negative_type="OTP", txn="DEBIT")
N("otp_06", "bank_sms",
  "Do not share OTP {otp}. {bank} will never ask for it. Txn of Rs.{amt} at "
  "{merchant} is pending verification.", negative_type="OTP", txn="DEBIT")
N("otp_07", "bank_sms",
  "{bank}: {otp} is your verification code for UPI registration. "
  "Valid {mins} mins.", negative_type="OTP", difficulty="medium")
N("otp_08", "bank_sms",
  "OTP {otp} for your {bank} A/c XX{acct} txn of Rs.{amt}. "
  "Valid for {mins} minutes.", negative_type="OTP", txn="DEBIT")
N("otp_09", "upi",
  "{app}: {otp} is your OTP for payment of ₹{amt} to {merchant}. "
  "Do not share.", negative_type="OTP", txn="DEBIT")
N("otp_10", "bank_sms",
  "{bank}: {otp} OTP for resetting your net banking password. Valid {mins} "
  "mins. Not for any transaction.", negative_type="OTP", difficulty="medium")
N("otp_11", "bank_sms",
  "{bank}: {otp} is OTP for txn of {amt} on A/c X{acct}. Do not share. "
  "Call 1800{phone6} if not u.", negative_type="OTP", txn="DEBIT")

# --- Merchant promos / offers -------------------------------------------------
N("promo_01", "bank_sms",
  "{bank}: Get {pct}% cashback up to Rs.{amt} on {merchant}. "
  "Offer valid till {date}. T&C apply.", negative_type="PROMO", promo=True)
N("promo_02", "bank_sms",
  "{bank}: Flat Rs.{amt} off on your next {merchant} order. "
  "Use code SAVE{pct}. Valid till {date}.", negative_type="PROMO", promo=True)
N("promo_03", "upi",
  "{app}: Win cashback up to ₹{amt} on payments to {merchant}. "
  "Offer ends {date}. T&C.", negative_type="PROMO", promo=True)
N("promo_04", "bank_sms",
  "{bank} Credit Card: Earn {pct}X reward points on {merchant}. "
  "Limited period offer. T&C.", negative_type="PROMO", promo=True)
N("promo_05", "bank_sms",
  "Shop for Rs.{amt} or more at {merchant} and get {pct}% cashback. "
  "Offer valid till {date}.", negative_type="PROMO", promo=True)
N("promo_06", "bank_sms",
  "{bank}: Pre-approved personal loan up to Rs.{amt} at {pct}% interest. "
  "Apply now. T&C.", negative_type="PROMO", promo=True)
N("promo_07", "bank_sms",
  "{bank}: Upgrade your credit card and get Rs.{amt} worth vouchers. "
  "Offer till {date}.", negative_type="PROMO", promo=True)
N("promo_08", "upi",
  "{app}: Refer a friend and earn ₹{amt}. Limited time offer.",
  negative_type="PROMO", promo=True)
N("promo_09", "bank_sms",
  "{bank}: No-cost EMI available on {merchant} purchases above Rs.{amt}. "
  "Know more.", negative_type="PROMO", promo=True)
N("promo_10", "bank_sms",
  "{bank}: Congratulations! You are eligible for a credit limit of Rs.{amt}. "
  "Activate now.", negative_type="PROMO", promo=True)
N("promo_11", "bank_app",
  "{merchant}: Mega sale! Up to {pct}% off. Minimum order Rs.{amt}. "
  "Ends {date}.", negative_type="PROMO", promo=True)
N("promo_12", "bank_sms",
  "{bank}: Pay your {merchant} bill before {date} and get Rs.{amt} cashback.",
  negative_type="PROMO", promo=True, bounds=(49, 2000))
N("promo_13", "bank_sms",
  "{bank}: Insurance cover starting at Rs.{amt}/month. Limited offer. T&C.",
  negative_type="PROMO", promo=True, bounds=(199, 5000))
N("promo_14", "upi",
  "{app}: Scratch card unlocked! You can win up to ₹{amt}. Tap to play.",
  negative_type="PROMO", promo=True)

# --- Bank service promos / KYC / product offers -------------------------------
N("bpromo_01", "bank_sms",
  "{bank}: Open a fixed deposit at {pct}% p.a. and get assured returns. "
  "Invest now. T&C.", negative_type="BANK_PROMO", difficulty="medium",
  promo=True)
N("bpromo_02", "bank_sms",
  "{bank}: Apply for a personal loan up to Rs.{amt} at {pct}% p.a. "
  "Instant approval.", negative_type="BANK_PROMO", difficulty="medium",
  promo=True)
N("bpromo_03", "bank_sms",
  "{bank}: Get {pct}% cashback on your first credit card bill payment. "
  "Offer till {date}.", negative_type="BANK_PROMO", difficulty="medium",
  promo=True, bounds=(49, 2000))
N("bpromo_04", "bank_sms",
  "{bank}: Update your KYC before {date} to avoid service interruption.",
  negative_type="BANK_PROMO", difficulty="medium", promo=True)
N("bpromo_05", "bank_sms",
  "{bank}: Enable UPI Lite for small payments. No PIN required below "
  "Rs.{amt}.", negative_type="BANK_PROMO", difficulty="medium", promo=True,
  bounds=(100, 1000))
N("bpromo_06", "bank_sms",
  "{bank}: Your KYC is due for renewal. Visit branch or app. "
  "Ignore if done.", negative_type="BANK_PROMO", difficulty="medium",
  promo=True)
N("bpromo_07", "bank_sms",
  "{bank}: Get a pre-approved credit card with limit up to Rs.{amt}. "
  "Apply in app.", negative_type="BANK_PROMO", difficulty="medium",
  promo=True)
N("bpromo_08", "bank_sms",
  "{bank}: Invest in mutual funds starting at Rs.{amt}. "
  "No account charges. T&C.", negative_type="BANK_PROMO",
  difficulty="medium", promo=True)

# --- Balance-only alerts ------------------------------------------------------
N("bal_01", "bank_sms",
  "{bank}: Your A/c XX{acct} balance is Rs.{bal} as on {date}. "
  "Ignore if already checked.", negative_type="BALANCE_ONLY",
  difficulty="medium")
N("bal_02", "bank_sms",
  "{bank}: Avl Bal in A/c XX{acct} is INR {bal}. "
  "No transaction in this period.", negative_type="BALANCE_ONLY",
  difficulty="medium")
N("bal_03", "bank_sms",
  "Balance update: {bank} A/c XX{acct} has Rs.{bal}. "
  "Check statement for details.", negative_type="BALANCE_ONLY",
  difficulty="medium")
N("bal_04", "bank_sms",
  "{bank}: Your credit card XX{acct} has an available limit of Rs.{limit}. "
  "Total outstanding Rs.{bal}.", negative_type="BALANCE_ONLY",
  difficulty="medium")
N("bal_05", "bank_sms",
  "{bank}: A/c XX{acct} balance Rs.{bal}. Last credit Rs.{amt}. "
  "For disputes call 1800{phone6}.", negative_type="BALANCE_ONLY",
  difficulty="hard")
N("bal_06", "upi",
  "{app}: Your wallet balance is ₹{bal}. Add money to continue.",
  negative_type="BALANCE_ONLY", difficulty="medium")
N("bal_07", "bank_sms",
  "{bank}: Minimum balance requirement met. A/c XX{acct} balance Rs.{bal}.",
  negative_type="BALANCE_ONLY", difficulty="medium")
N("bal_08", "bank_sms",
  "{bank}: Your account balance as of {date} is Rs.{bal}. "
  "Thank you for banking with us.", negative_type="BALANCE_ONLY",
  difficulty="medium")
N("bal_09", "bank_sms",
  "A/c X{acct} Avl Bal is {bal} as on {date}. Call 1800{phone6} for help.",
  negative_type="BALANCE_ONLY", difficulty="hard")

# --- Statements / bills due ---------------------------------------------------
N("stmt_01", "bank_sms",
  "{bank}: Your credit card statement for XX{acct} is ready. "
  "Total due Rs.{amt}, minimum due Rs.{min}. Due date {date}.",
  negative_type="STATEMENT", difficulty="medium")
N("stmt_02", "bank_sms",
  "{bank}: Statement for A/c XX{acct} for {month} is available. "
  "Total spends Rs.{amt}. View in app.", negative_type="STATEMENT",
  difficulty="medium")
N("stmt_03", "bank_sms",
  "{bank}: Your e-statement is ready. Closing balance Rs.{bal}. "
  "Password is your DOB.", negative_type="STATEMENT", difficulty="medium")
N("stmt_04", "bank_sms",
  "{bank}: Credit card bill of Rs.{amt} due on {date}. "
  "Pay now to avoid late fee.", negative_type="STATEMENT",
  difficulty="medium")
N("stmt_05", "bank_sms",
  "{bank}: Annual account summary for A/c XX{acct}. Total credits Rs.{amt}, "
  "total debits Rs.{bal}.", negative_type="STATEMENT", difficulty="medium")
N("stmt_06", "bank_sms",
  "Reminder: Your {merchant} bill of Rs.{amt} is due on {date}. Pay before due date.",
  negative_type="STATEMENT", difficulty="hard")

# --- Credit score alerts ------------------------------------------------------
N("score_01", "email",
  "Hi,\nYour {bureau} credit score is {score} as of {month}.\n"
  "Check your report to see the factors affecting your score.\n"
  "This alert does not impact your score.",
  negative_type="CREDIT_SCORE", difficulty="easy",
  title="{gmail} · {bureau}: Your credit score is {score}")
N("score_02", "generic",
  "{bureau}: Your score changed to {score} this month. "
  "View report in app.", negative_type="CREDIT_SCORE", difficulty="easy")
N("score_03", "generic",
  "Your credit score is {score}, better than {pct}% of users. "
  "Check {bureau} report.", negative_type="CREDIT_SCORE", difficulty="easy")
N("score_04", "email",
  "Your credit score is now {score}.\nLog in to view your updated report, "
  "factors and monthly trend for {month}.\nNo payment is needed for this alert.",
  negative_type="CREDIT_SCORE", difficulty="easy",
  title="{gmail} · {bureau}: Score alert - your credit score is now {score}")

# --- Chat summaries and forwarded chat noise ---------------------------------
N("chat_01", "chat",
  "{count} messages from {chats} chats {sender}: {preview}",
  negative_type="CHAT_SUMMARY", difficulty="hard")
N("chat_02", "chat", "{sender}: {preview}",
  negative_type="CHAT_SUMMARY", difficulty="hard")
N("chat_03", "chat", "{count} new messages\n{sender}: {preview}",
  negative_type="CHAT_SUMMARY", difficulty="hard")
N("chat_04", "chat", "WhatsApp: {sender} sent a message: {preview}",
  negative_type="CHAT_SUMMARY", difficulty="hard")
N("chat_05", "chat",
  "{count} messages from {chats} chats\n{sender}: {preview}\n"
  "{sender2}: {preview2}", negative_type="CHAT_SUMMARY", difficulty="hard")
N("chat_06", "chat", "{sender}: {preview} (Forwarded many times)",
  negative_type="CHAT_SUMMARY", difficulty="hard")
N("chat_07", "chat",
  "You have {count} unread messages from {chats} chats. {sender}: {preview}",
  negative_type="CHAT_SUMMARY", difficulty="hard")
N("chat_08", "chat", "{sender}: {preview}\nTap to open chat",
  negative_type="CHAT_SUMMARY", difficulty="hard")

# --- Social app notifications -------------------------------------------------
N("social_01", "social", "Instagram: {username} sent you a reel.",
  negative_type="SOCIAL", difficulty="easy")
N("social_02", "social", "Instagram: {username} liked your post.",
  negative_type="SOCIAL", difficulty="easy")
N("social_03", "social",
  "You have {count} new notifications from {app}.",
  negative_type="SOCIAL", difficulty="easy")
N("social_04", "social",
  "New comment from {username}: {comment}",
  negative_type="SOCIAL", difficulty="easy")
N("social_05", "social", "{username} started following you.",
  negative_type="SOCIAL", difficulty="easy")
N("social_06", "social",
  "Reddit: {count} new posts in r/{subreddit}.",
  negative_type="SOCIAL", difficulty="easy")
N("social_07", "social", "{username} mentioned you in a comment.",
  negative_type="SOCIAL", difficulty="easy")
N("social_08", "social",
  "YouTube: {channel} uploaded: {video}",
  negative_type="SOCIAL", difficulty="easy")
N("social_09", "social", "X: {username} posted: {tweet}",
  negative_type="SOCIAL", difficulty="easy")
N("social_10", "social", "Snapchat: {username} sent you a snap.",
  negative_type="SOCIAL", difficulty="easy")

# --- Email and job alerts -----------------------------------------------------
# Gmail titles use the real notification shape: "<account> · <subject>", with the
# email body in the text. This is a negative sample, sharing the exact same
# package and title shape as the positive bank-alert emails.
N("news_01", "email",
  "Hi,\n{company} is hiring for {role} and your profile matches the requirements.\n"
  "Stipend up to ₹{amt}/month. Apply for free before {date}.\n"
  "You received this job alert because your profile is active.",
  negative_type="NEWS_JOB", difficulty="easy",
  title="{gmail} · {company} is hiring {role} | Apply Now",
  bounds=(5000, 90000))
N("news_02", "linkedin",
  "LinkedIn: {count} new jobs match your profile. {role} at {company}.",
  negative_type="NEWS_JOB", difficulty="easy")
N("news_03", "linkedin",
  "Indeed: {role} at {company} in {city}. Apply now.",
  negative_type="NEWS_JOB", difficulty="easy")
N("news_04", "generic", "Google News: {headline} | {month}",
  negative_type="NEWS_JOB", difficulty="easy")
N("news_05", "linkedin",
  "Naukri: {count} recruiters from {company} viewed your profile.",
  negative_type="NEWS_JOB", difficulty="easy")
N("news_06", "email",
  "Reddit: \"{subject}\"\nr/{subreddit} · New discussion\n"
  "LinkedIn: {role} at {company} is hiring\n"
  "ChatGPT: Expiring soon: Your free month of Plus",
  negative_type="NEWS_JOB", difficulty="easy",
  title="{gmail} · 2 new messages")
N("news_07", "email",
  "Hi,\nYou are invited to the {company} Student Partner Program.\n"
  "Earn rewards up to ₹{amt} in a year while studying.\n"
  "Participate in online contests and build your profile. Register before {date}.",
  negative_type="NEWS_JOB", difficulty="easy",
  title="{gmail} · {company} Student Partner Program: Apply now",
  bounds=(1000, 100000))
N("news_08", "email",
  "Thanks for filling out this form: Student Feedback on Placement "
  "Preparedness & Improvement Initiatives.\nYour response has been recorded. "
  "A copy of your receipt is attached.\nYour feedback helps us improve.",
  negative_type="NEWS_JOB", difficulty="easy",
  title="{gmail} · Forms Response Receipts")

# --- Generic app notifications ------------------------------------------------
N("gen_01", "generic", "{app}: Now playing {song} by {artist}.",
  negative_type="GENERIC", difficulty="easy")
N("gen_02", "generic", "{app}: {count} new songs added to your playlist.",
  negative_type="GENERIC", difficulty="easy")
N("gen_03", "generic", "{app}: Your alarm is set for {time}.",
  negative_type="GENERIC", difficulty="easy")
N("gen_04", "generic", "{app}: Battery at {count}%. Charge your phone.",
  negative_type="GENERIC", difficulty="easy")
N("gen_05", "generic", "{app}: {count} new levels available. Play now.",
  negative_type="GENERIC", difficulty="easy")
N("gen_06", "generic", "{app}: Your order #{count} is out for delivery.",
  negative_type="GENERIC", difficulty="easy")
N("gen_07", "generic", "{app}: Update {version} available. Tap to install.",
  negative_type="GENERIC", difficulty="easy")
N("gen_08", "generic", "{app}: {count} new episodes available.",
  negative_type="GENERIC", difficulty="easy")

# --- Merchant app order status / cart noise ----------------------------------
# Merchant apps push plenty of messages that mention an amount but are not a payment:
# order confirmations (cash on delivery), cart reminders, delivery updates and rating
# prompts. They are deliberately kept in the negative set so `merchant_pkg` cannot be
# learned as "this package means money moved" — the wording has to decide.
N("ost_01", "merchant_app",
  "{app}: Your order of ₹{amt} has been placed. Pay on delivery.",
  negative_type="ORDER_STATUS", merchant_kind="none", difficulty="hard",
  bounds=(99, 5000))
N("ost_02", "merchant_app",
  "{app}: Order #{count} is out for delivery. Total payable ₹{amt}.",
  negative_type="ORDER_STATUS", merchant_kind="none", difficulty="hard",
  bounds=(99, 5000))
N("ost_03", "merchant_app",
  "{app}: Your order is confirmed. Order total ₹{amt}. Arriving by {time}.",
  negative_type="ORDER_STATUS", merchant_kind="none", difficulty="hard",
  bounds=(99, 5000))
N("ost_04", "merchant_app",
  "{app}: Items in your cart are waiting. Complete your ₹{amt} order today.",
  negative_type="ORDER_STATUS", merchant_kind="none", difficulty="hard",
  bounds=(99, 5000))
N("ost_05", "merchant_app",
  "{app}: Payment pending for your order of ₹{amt}. Pay now to confirm.",
  negative_type="ORDER_STATUS", merchant_kind="none", difficulty="hard",
  bounds=(99, 5000))
N("ost_06", "merchant_app",
  "{app}: How was your recent order of ₹{amt}? Rate your experience.",
  negative_type="ORDER_STATUS", merchant_kind="none", difficulty="hard",
  bounds=(99, 5000))
N("ost_07", "merchant_app",
  "{app}: Get {pct}% off on your next order above ₹{amt}. Offer ends {date}.",
  negative_type="ORDER_STATUS", merchant_kind="none", difficulty="hard",
  bounds=(99, 5000), promo=True)
N("ost_08", "merchant_app",
  "{app}: Your order of ₹{amt} has been cancelled. Refund, if any, will follow.",
  negative_type="ORDER_STATUS", merchant_kind="none", difficulty="hard",
  bounds=(99, 5000), status="CANCELLED")

# --- Failed transactions ------------------------------------------------------
N("fail_01", "bank_sms",
  "{bank}: Txn of Rs.{amt} to {merchant} failed on {date}. "
  "Amount will be reversed within {days} days. Ref {utr}.",
  negative_type="FAILED_TXN", status="FAILED", fin=True, txn="DEBIT")
N("fail_02", "bank_sms",
  "{bank}: Payment of INR {amt} to {merchant} could not be completed. "
  "No amount debited. Ref {utr}.", negative_type="FAILED_TXN",
  status="FAILED", fin=True, txn="DEBIT")
N("fail_03", "bank_sms",
  "{bank}: UPI txn of Rs.{amt} to {merchant} declined due to insufficient "
  "balance. Ref {utr}.", negative_type="FAILED_TXN", status="FAILED",
  fin=True, txn="DEBIT")
N("fail_04", "upi",
  "{app}: ₹{amt} payment to {merchant} failed. Try again. UPI Ref {utr}.",
  negative_type="FAILED_TXN", status="FAILED", fin=True, txn="DEBIT")
N("fail_05", "bank_sms",
  "{bank}: Your txn at {merchant} for Rs.{amt} was unsuccessful. "
  "Card XX{acct}. Ref {utr}.", negative_type="FAILED_TXN", status="FAILED",
  fin=True, txn="DEBIT")
N("fail_06", "bank_sms",
  "{bank}: Failed txn of Rs.{amt} on A/c XX{acct} at {merchant}. "
  "If debited, will be reversed in {days} days.", negative_type="FAILED_TXN",
  status="FAILED", fin=True, txn="DEBIT")
N("fail_07", "bank_sms",
  "Dear UPI user A/C X{acct} txn of {amt} failed on date {date} Refno {utr}. "
  "No amount debited.", negative_type="FAILED_TXN", status="FAILED",
  fin=True, txn="DEBIT")
N("fail_08", "bank_sms",
  "{bank}: Payment of {amt} to {merchant} could not be processed. Ref {utr}.",
  negative_type="FAILED_TXN", status="FAILED", fin=True, txn="DEBIT")

# --- Pending transactions -----------------------------------------------------
N("pend_01", "bank_sms",
  "{bank}: Txn of Rs.{amt} to {merchant} is pending. We will update you once "
  "processed. Ref {utr}.", negative_type="PENDING_TXN", status="PENDING",
  fin=True, txn="DEBIT")
N("pend_02", "upi",
  "{app}: Payment of ₹{amt} to {merchant} is processing. Do not retry. "
  "UPI Ref {utr}.", negative_type="PENDING_TXN", status="PENDING",
  fin=True, txn="DEBIT")
N("pend_03", "bank_sms",
  "{bank}: Rs.{amt} debit to {merchant} is on hold. Ref {utr}.",
  negative_type="PENDING_TXN", status="PENDING", fin=True, txn="DEBIT")
N("pend_04", "bank_sms",
  "{bank}: Your UPI txn of INR {amt} to {merchant} is pending confirmation. "
  "Ref {utr}.", negative_type="PENDING_TXN", status="PENDING", fin=True,
  txn="DEBIT")
N("pend_05", "upi",
  "{app}: ₹{amt} to {merchant} is pending at bank. Usually takes {mins} "
  "minutes.", negative_type="PENDING_TXN", status="PENDING", fin=True,
  txn="DEBIT")

# --- Reversals ----------------------------------------------------------------
N("rev_01", "bank_sms",
  "{bank}: Txn of Rs.{amt} to {merchant} was reversed. Rs.{amt} credited back "
  "to A/c XX{acct}. Ref {utr}.", negative_type="REVERSED",
  status="REVERSED", fin=True, txn="DEBIT")
N("rev_02", "bank_sms",
  "{bank}: Reversal of INR {amt} for txn at {merchant} completed. "
  "Avl Bal Rs.{bal}. Ref {utr}.", negative_type="REVERSED",
  status="REVERSED", fin=True, txn="DEBIT")
N("rev_03", "upi",
  "{app}: ₹{amt} refunded to source for failed payment to {merchant}. "
  "UPI Ref {utr}.", negative_type="REVERSED", status="REVERSED", fin=True,
  txn="DEBIT")
N("rev_04", "bank_sms",
  "{bank}: Your disputed txn of Rs.{amt} at {merchant} has been reversed. "
  "Ref {utr}.", negative_type="REVERSED", status="REVERSED", fin=True,
  txn="DEBIT")

# --- Collect requests ---------------------------------------------------------
N("coll_01", "upi",
  "{app}: {merchant} has requested ₹{amt}. Approve to pay. UPI Ref {utr}.",
  negative_type="COLLECT_REQUEST", status="REQUESTED", fin=True, txn="DEBIT")
N("coll_02", "upi",
  "{app}: Payment request of ₹{amt} from {person}. Open app to approve.",
  negative_type="COLLECT_REQUEST", status="REQUESTED", fin=True, txn="DEBIT",
  merchant_kind="person")
N("coll_03", "bank_sms",
  "{bank}: Collect request of Rs.{amt} from {merchant} is pending. "
  "Do not approve if not expected.", negative_type="COLLECT_REQUEST",
  status="REQUESTED", fin=True, txn="DEBIT")
N("coll_04", "upi",
  "{app}: {person} requested ₹{amt}. Request expires in {mins} minutes.",
  negative_type="COLLECT_REQUEST", status="REQUESTED", fin=True,
  txn="DEBIT", merchant_kind="person")

# --- Mandates -----------------------------------------------------------------
N("mand_01", "bank_sms",
  "{bank}: Mandate of Rs.{amt} created for {merchant}. Auto-debit will start "
  "from {date}. Ref {utr}.", negative_type="MANDATE", status="MANDATE",
  fin=True, txn="DEBIT")
N("mand_02", "upi",
  "{app}: Autopay mandate for ₹{amt} to {merchant} is active. Manage in app.",
  negative_type="MANDATE", status="MANDATE", fin=True, txn="DEBIT")
N("mand_03", "bank_sms",
  "{bank}: UPI mandate of Rs.{amt} for {merchant} registered. Ref {utr}.",
  negative_type="MANDATE", status="MANDATE", fin=True, txn="DEBIT")
N("mand_04", "bank_sms",
  "{bank}: e-mandate for {merchant} of INR {amt} is pending authentication. "
  "Ref {utr}.", negative_type="MANDATE", status="MANDATE", fin=True,
  txn="DEBIT")
N("mand_05", "bank_sms",
  "{bank}: Upcoming Autopay of Rs.{amt} for {merchant} scheduled on {date}. "
  "Maintain sufficient balance in A/c XX{acct}.", negative_type="MANDATE",
  status="MANDATE", fin=True, txn="DEBIT")
N("mand_06", "upi",
  "{app}: UPI AutoPay reminder - ₹{amt} to {merchant} will be debited on {date}.",
  negative_type="MANDATE", status="MANDATE", fin=True, txn="DEBIT")

# --- Reward points ------------------------------------------------------------
N("rew_01", "upi",
  "{app}: You earned {count} reward points on your last payment to {merchant}.",
  negative_type="REWARD", difficulty="easy")
N("rew_02", "bank_sms",
  "{bank}: {count} reward points credited to your card XX{acct}. Redeem now.",
  negative_type="REWARD", difficulty="easy")
N("rew_03", "upi",
  "{app}: Congratulations! You won {count} coins. "
  "Use them on your next order.", negative_type="REWARD", difficulty="easy")
N("rew_04", "bank_sms",
  "{bank}: You have {count} reward points expiring on {date}. Redeem now.",
  negative_type="REWARD", difficulty="easy")

# --- Same-source / same-package hard negatives --------------------------------
# Real Gmail inbox noise: promos, bank product emails, OTPs, statements and
# digests. Sharing com.google.android.gm with positive bank alerts means the
# package cannot be mapped to either class.
N("promo_15", "email",
  "Wear a fragrance that defines you.\nPremium scents starting at ₹{amt}.\n"
  "Get a free vanity bag on orders above ₹{amt}. Shop now before {date}.\n"
  "Unsubscribe from marketing emails.",
  negative_type="PROMO", promo=True, difficulty="easy",
  title="{gmail} · Premium Scents Under ₹{amt}!", bounds=(299, 799))
N("promo_16", "email",
  "Your Buy 1 Get 1 FREE pre-access is now ACTIVE!\n"
  "Enjoy early shopping and a FREE vanity bag on orders above Rs.{amt}.\n"
  "Avail now before the offer ends {date}. -PILGRIM",
  negative_type="PROMO", promo=True, difficulty="easy",
  title="{gmail} · Buy 1 Get 1 FREE is live!", bounds=(499, 1299))
N("promo_17", "messaging",
  "Fwd: {bank}: Get {pct}% cashback up to Rs.{amt} on {merchant}. "
  "Offer valid till {date}. T&C apply.",
  negative_type="PROMO", promo=True, difficulty="hard",
  bounds=(49, 3000))
N("promo_18", "messaging",
  "Fwd many times: Flat ₹{amt} off on your next order at {merchant}! "
  "Use code SAVE{pct}. Limited period offer.",
  negative_type="PROMO", promo=True, difficulty="hard",
  bounds=(49, 2000))
N("promo_19", "wallet",
  "{app}: Load money into your wallet and get up to ₹{amt} cashback. "
  "Offer valid till {date}. T&C apply.",
  negative_type="PROMO", promo=True, difficulty="hard",
  bounds=(49, 2000))
N("promo_20", "card",
  "{bank}: Get Rs.{amt} cashback on your Credit Card XX{acct} spends at "
  "{merchant}. Offer valid till {date}. T&C apply.",
  negative_type="PROMO", promo=True, difficulty="hard",
  bounds=(49, 3000))
N("promo_21", "merchant_app",
  "Special recharge pack with {pct}% extra benefits. Limited numbers available "
  "on selected plans. Book now before {date}. T&C apply.",
  title="Limited Numbers Available", negative_type="PROMO", promo=True,
  merchant_kind="none", difficulty="medium", apps=TELECOM_APPS,
  bounds=(149, 999))
N("bpromo_09", "email",
  "Dear Customer,\nGrow your savings with a {bank} Fixed Deposit at {pct}% p.a.\n"
  "Start investing from Rs.{amt}. No account charges. Invest now before {date}.",
  negative_type="BANK_PROMO", promo=True, difficulty="medium",
  title="{gmail} · {bank}: Grow your savings with a Fixed Deposit",
  bounds=(999, 25000))
N("otp_12", "email",
  "Dear Customer,\n{otp} is your One Time Password for {bank} net banking login "
  "for a transaction of Rs.{amt} at {merchant}.\nValid for {mins} minutes. "
  "Do not share this code with anyone.",
  negative_type="OTP", txn="DEBIT", difficulty="medium",
  title="{gmail} · {bank}: One Time Password (OTP)", bounds=(10, 20000))
N("stmt_07", "email",
  "Dear Customer,\nYour {bank} account statement for {month} is attached.\n"
  "Total debits: Rs.{amt}. Closing balance: Rs.{bal}.\n"
  "The statement is password protected.",
  negative_type="STATEMENT", difficulty="medium",
  title="{gmail} · {bank}: Your e-statement for {month} is ready")
N("stmt_08", "email",
  "Please find your monthly credit card summary for {month}.\n"
  "Total spends Rs.{amt}, minimum due Rs.{min}, due date {date}.\n"
  "Pay now to avoid late fee.",
  negative_type="STATEMENT", difficulty="medium",
  title="{gmail} · Your {bank} Credit Card statement is ready")
N("social_11", "email",
  "Top posts in r/{subreddit} this week:\n{headline}\n"
  "Join the conversation and see more posts in the app.",
  negative_type="SOCIAL", difficulty="easy",
  title="{gmail} · Reddit Digest: Top posts in r/{subreddit}")
N("chat_09", "chat",
  "Fwd: {bank} alert - Rs.{amt} debited? Check before paying. "
  "Forwarded many times in {sender}.",
  negative_type="CHAT_SUMMARY", difficulty="hard",
  merchant_kind="none")
N("chat_10", "chat",
  "{person}: Hey, saw a message saying ₹{amt} was debited from your account. "
  "Is it really you?",
  negative_type="CHAT_SUMMARY", difficulty="hard",
  merchant_kind="none", bounds=(100, 5000))

# Non-SMS sources also exist in the noise class: failed/declined card and ATM
# alerts, wallet promos/balance, failed payment screenshots and forwarded promos.
N("fail_09", "card",
  "{bank}: Your Credit Card XX{acct} txn of Rs.{amt} at {merchant} was declined. "
  "Avl limit Rs.{limit}. Ref {utr}.",
  negative_type="FAILED_TXN", status="FAILED", fin=True, txn="DEBIT")
N("fail_10", "atm",
  "{bank}: ATM withdrawal of Rs.{amt} at {atm} failed. Amount not debited. "
  "Ref {utr}.",
  negative_type="FAILED_TXN", status="FAILED", fin=True, txn="DEBIT",
  merchant_kind="none")
N("fail_11", "wallet",
  "{app}: Wallet load of ₹{amt} failed. No amount deducted. Ref {utr}.",
  negative_type="FAILED_TXN", status="FAILED", fin=True, txn="DEBIT")
N("fail_12", "screenshot",
  "{app}\nPayment Failed\n₹{amt}\nTo {merchant}\nUPI Ref {utr}\nTry again",
  negative_type="FAILED_TXN", status="FAILED", fin=True, txn="DEBIT",
  style="upper", difficulty="ocr")
N("pend_06", "atm",
  "{bank}: Cash deposit of Rs.{amt} at {atm} is pending confirmation. "
  "Ref {utr}.",
  negative_type="PENDING_TXN", status="PENDING", fin=True, txn="DEBIT",
  merchant_kind="none")
N("bal_10", "wallet",
  "{app}: Your wallet balance is ₹{bal}. Add money to continue.",
  negative_type="BALANCE_ONLY", difficulty="medium")
N("bal_11", "screenshot",
  "{app}\nAvailable Balance\n₹{bal}\n{date2}",
  negative_type="BALANCE_ONLY", style="upper", difficulty="ocr")
N("ost_09", "screenshot",
  "{app}\nOrder Summary\nTotal: ₹{amt}\nPay on delivery\n{merchant}\n{date2}",
  negative_type="ORDER_STATUS", status="PENDING", style="upper",
  difficulty="ocr", merchant_kind="none", bounds=(99, 5000))
N("ost_10", "email",
  "Hi,\nYour {merchant} order of ₹{amt} has been delivered.\n"
  "We hope you love it. Rate your experience in the app.\n"
  "Payment for this order is already complete. No action needed.",
  negative_type="ORDER_STATUS", difficulty="hard",
  title="{gmail} · Your {merchant} order has been delivered",
  bounds=(99, 5000))
N("news_09", "messaging",
  "Fwd: Hello everyone, {company} is hiring {role} in {city}. "
  "Stipend up to ₹{amt}/month. Share with your friends.",
  negative_type="NEWS_JOB", difficulty="hard", bounds=(5000, 80000))
