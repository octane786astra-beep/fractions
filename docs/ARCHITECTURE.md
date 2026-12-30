# Architecture

Two Gradle modules: `:app` is the launcher, `:fakechat` is a small app that posts made-up chat notifications for testing.

## Packages in `:app`

| Package | Holds |
|---|---|
| `core/theme` | Colours, type, sizes, motion, the four themes |
| `core/ui` | Shared controls |
| `core/data` | Room, DataStore, repositories |
| `core/system` | Everything that talks to Android system services |
| `feature/*` | `tiles`, `root`, `conversations`, `usage`, `settings`, `onboarding` |
| `shell` | Pager, input bar and search. Joins the features |

## Rules

- Features never import each other. What they share lives in `core`.
- Feature code uses theme tokens, never raw colours or sizes. Interface text lives in `strings*.xml`.
- A feature that needs a permission has three states: not granted, empty and working.
- Nothing reads files, the network or icons on the main thread.
- User state is saved at once, because Android can end a launcher at any time.
- Message and notification contents are never logged.
- Pure logic has unit tests: sorting apps into categories, usage maths, calculator, converter, widget grid, conversation grouping.

## Background work

| Part | Runs when |
|---|---|
| Accessibility service | Android reports that another app came to the front |
| `LimitService` | Only without the accessibility service, and only while a usage goal exists |
| Notification listener | Android delivers a notification |
| Weather | A weather card is in view and its forecast is old |
