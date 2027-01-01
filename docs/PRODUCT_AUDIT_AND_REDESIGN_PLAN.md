# MizanFlow Product Audit and Redesign Plan

Status: initial source-code audit; visual/device validation is still required.
Base audited: `develop` at `22542edcbdd3bc1239afa061317950ed8375d8ee`.

## Product decision

Treat the current app as an early functional prototype, not a launch candidate. Preserve financial-domain work only where it passes a fresh review. Rework the product experience around real household-finance tasks rather than continuing to add isolated screens.

## Confirmed source-level findings

1. **Navigation is incomplete.** The app defines Home, Accounts, Activity, Cards, Reports and More, but the bottom bar deliberately omits Cards. Cards are only reachable from Accounts. More opens an empty placeholder.
2. **Dashboard hierarchy is weak.** Home is primarily a list of account cards followed by an all-time summary. It does not yet lead with a clear period-aware financial position, actionable next steps, or a concise recent-activity view.
3. **Activity is overloaded.** TransactionsScreen places many unrelated actions (income, expense, transfer, cash withdrawal, adjustment, categories, statement import, history, hidden activity) in one vertical action area before the transaction list. This makes a core daily workflow harder to scan.
4. **CSV import exposes implementation details.** The UI asks users to type a Java date pattern such as `dd.MM.uuuu`; that is not an appropriate consumer-facing interaction. It defaults to one locale-specific format and strict parsing rejects valid files with other date conventions.
5. **Product documentation is inconsistent.** README says statement import is not implemented although import parser, preview, repository, history and UI code exist. The feature still needs end-to-end verification and must not be represented as production-ready.
6. **Visual system needs a deliberate pass.** The root currently applies the default `MaterialTheme` directly. A branded, consistent design system and component hierarchy have not been established in the inspected app entry point.
7. **A passing build is not product validation.** The app needs real-device workflow testing, accessibility checks, empty/error/loading states, and data-integrity scenarios.

## Non-negotiable financial behaviour to preserve and re-verify

- Internal transfers between owned accounts never count as income or expense.
- Cash withdrawals move value into a cash account; only a fee is an expense.
- Cross-currency transfers preserve both amounts, currencies and exchange rate.
- Refunds remain linked to the original expense and reduce net expenses correctly.
- Hidden records continue to affect the ledger; excluded/voided records follow explicit rules.
- Monetary calculations use decimal-safe arithmetic; never aggregate unlike currencies.
- Imports are previewed, duplicate-aware, auditable and reversible; ambiguous dates must never be guessed.

## Redesign sequence

### Gate 1 — Product and workflow definition
Define the primary user journeys and information architecture before changing screen layouts:
- First launch and account setup
- Home financial overview
- Add income / expense in a few clear steps
- Transfer between own accounts
- Import a bank statement and resolve date/column ambiguity
- Review transactions, search/filter, edit and categorise
- Monthly reports and budgets
- Cards and account settings

### Gate 2 — Visual design system
Create and validate:
- Brand colour, typography, spacing, shape and elevation tokens
- Navigation model that exposes the most-used destinations
- Reusable balance, account, transaction, chart, empty-state and form components
- Responsive layouts for small and large Android screens
- English, Arabic RTL and Slovak layouts
Do not copy a competitor's screen; use competitor research to evaluate hierarchy and usability.

### Gate 3 — Implement the core experience
Prioritise dashboard, transaction entry/list, account management and statement import. Remove or hide placeholder destinations until they contain real functionality. Keep advanced controls out of the primary path.

### Gate 4 — Quality and acceptance
For each workflow, test success, invalid input, cancellation, app restart, empty data, duplicate data, offline use and migration safety. Verify ledger balances and reports against hand-calculated fixtures. Run automated tests and physical-device tests. Do not label an APK test-ready until the core acceptance suite passes.

## Current scope boundary

Do not add Open Banking, NFC payments, cloud sync, subscriptions or family sharing during this redesign gate. First make local financial records accurate, understandable, recoverable and pleasant to manage.
