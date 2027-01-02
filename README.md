# MizanFlow

A native Android personal-finance app, built with Kotlin, Jetpack Compose, Material 3, Room, and a testable MVVM/domain architecture.

## Current implementation status

MizanFlow is under active development. The `develop` branch currently includes:

- Account creation, editing, archiving, and restoration.
- Tracked bank-card records linked to accounts. Only the last four digits are stored; full card numbers, CVV, and PINs are not collected.
- Income and expense transactions, editing, hiding, restoring, exclusion/re-inclusion, and controlled deletion.
- Internal transfers between owned accounts, including cross-currency amounts and stored exchange rates.
- Cash withdrawals represented as transfers into a Cash account. The withdrawal itself is not income or expense; a transfer fee is recorded as an expense.
- Linked partial refunds, with reversal/audit history and protection against refund totals exceeding the original expense.
- Balance adjustments with explicit credit/debit direction and a required reason; reversals preserve the audit record.
- Income and expense categories, merchant names, category editing/archive/restore, and merchant-wide recategorisation.
- A live account ledger and home summary, with totals kept separate by currency.
- Monthly reports showing income, expenses, refunds, net expenses, and category spending by currency.
- Monthly expense budgets by category and currency, including progress, remaining amount, and overspend.
- CSV bank-statement import with column mapping, date-format selection/detection, preview, duplicate identification, import batches, and reversible batch history. This feature remains under validation and should not be treated as production-ready until real bank exports have passed device testing.

The Room database is currently at schema version 11. Database migrations are versioned and migration tests have been added for key schema transitions.

**Verification:** CI is run for pull requests and integration changes. Check the latest GitHub Actions run on `develop` for the current build and unit-test result. A successful CI run is not a substitute for testing on a physical Android device. The project is not yet a release-signed production app.

## Product principles

- Financial correctness before feature breadth.
- Offline-first local records; no bank login credentials are requested or stored.
- Internal transfers do not count as income or expense.
- Never combine amounts from different currencies into one total.
- Keep monetary values as decimal text and use `BigDecimal` for financial arithmetic.
- Keep reversals, voids, exclusions, and other material changes traceable.
- Support English, Arabic (RTL), and Slovak (LTR).

## Technology

- Kotlin and native Android
- Jetpack Compose and Material 3
- Room persistence
- MVVM with domain/data/presentation separation
- JDK 17 and Gradle 8.13 in CI
- GitHub Actions for Android build and unit tests

## Supported account currencies

`EUR`, `USD`, `IQD`, `GBP`, `CZK`, `HUF`, `PLN`, `SAR`, and `AED`.

An account's currency is fixed after creation. Create a separate account to hold another currency.

## Financial behaviour

- **Income:** increases the selected account balance and contributes to income totals.
- **Expenses:** decrease the selected account balance and contribute to expense totals.
- **Internal transfers:** move value between two owned accounts. They are stored separately and excluded from income/expense totals.
- **Cross-currency transfers:** retain source amount, destination amount, both currencies, and the applied exchange rate.
- **Transfer fees:** are recorded as linked expenses. They cannot be independently excluded or deleted; cancelling the owning transfer reverses the transfer and excludes its linked fee atomically.
- **Cash withdrawals:** move money from a non-cash account to a Cash account. The withdrawal is not an expense; any fee is.
- **Refunds:** are linked to an original expense, reduce net expenses, and remain separately visible in reports. Partial refunds are supported.
- **Adjustments:** change an account balance without being classified as income or expense. Each requires an explicit direction and reason.
- **Hidden transactions:** remain part of the ledger and continue affecting balances.
- **Excluded or voided events:** remain stored but do not affect the applicable ledger/report calculations.
- **Budgets:** are monthly, category-specific, and currency-specific. Refunds reduce the net spend of the original expense category.

## Not implemented yet

The following are planned or under evaluation and must not be treated as available features:

- Production-grade bank statement import across real bank formats; the current CSV import implementation is present but still requires broader real-world and physical-device validation.
- Open Banking, live bank feeds, and automatic bank transaction synchronisation.
- NFC/contactless payments, card issuing, or card payment processing.
- Credit-card liability and statement-settlement accounting.
- Encrypted backup, cloud synchronisation, and restore workflows.
- Savings goals, family profiles, subscriptions, and commercial billing.
- Final release hardening, security assessment, and production signing.

Open Banking and provider integration will be evaluated only after the local ledger and real-device experience have been validated.

## Security and data handling

- Never commit API keys, signing keys, credentials, bank access tokens, or personal financial data.
- Do not request or store bank passwords, full card numbers, CVV, or PINs.
- Card records retain only the last four digits.
- Do not claim GDPR or OWASP MASVS compliance until the corresponding controls have been implemented and assessed.

## Branching and verification

- `main`: stable reviewed work.
- `develop`: integration branch.
- Feature branches: focused changes merged through pull requests.
- Do not merge changes that fail required checks.
- Report actual build/test results; planned tests are not passed tests.
- A code change or successful CI run does not prove correct behaviour on a physical device.
