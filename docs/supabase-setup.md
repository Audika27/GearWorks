# GearWorks Supabase setup: cloud backup foundation

Status: project `GearWorks` exists on the Free plan in Asia-Pacific (Mumbai). The migration is deployed. The Android Hero screen includes email/password account access and explicit cloud save/restore; local saves remain the default. Initial RLS and privilege checks passed. A player verified email, logged in and uploaded the first save; the database confirmed revision 1 with stats, equipment and Factory data. A stale revision was rejected without changing that save. Separate two-account isolation and real cross-device tests are still required.

## Project setup

1. The GearWorks Free project is created. The owner keeps the database password privately; never put it in chat, source files, or Git. The current project region is Mumbai; creating a future project in Singapore may reduce latency for Indonesian players.
2. Email/password authentication is enabled. The default email confirmation link currently redirects to localhost after confirming; the account is verified despite that confusing page. Configure a secure production confirmation redirect before launch. Supabase's default SMTP only delivers to pre-authorized organization members; set up custom SMTP before asking arbitrary players to register.
3. The migration `supabase/migrations/202611020001_cloud_save.sql` was applied to this new project. Test it with two separate test accounts before real players use it.
4. Android uses the project URL and **publishable** key. Never put a secret/service-role key or database password into an APK, repository, screenshots, or chat.

## Cloud save contract

The existing version-3 `LocalGameStore` JSON is an **untrusted personal backup**. Authenticated players can read only their own backup. `write_player_cloud_save(snapshot, expected_revision)` creates a first backup with revision 0 or updates the revision last read. A conflict means another device changed it and must lead to a choice, never a silent overwrite. The server assigns timestamps and revisions. Validate imported snapshots before replacing local data and preserve a recoverable local backup.

Do not send a local save as a trusted balance or score. Before competitive online launch, implement server-owned balances, inventory, upgrade transactions, AFK claims using server time, idempotency, and server-verified leaderboard writes. Chat moderation and rate limits are also future work. A cloud backup cannot by itself prevent manipulation.

## Remaining work before connection

- Test signup and confirmation with a second real account, sign-out and account switching. Sessions currently stay in memory and require sign-in again after restarting the app.
- Configure an appropriate confirmation redirect and production SMTP. Supabase default SMTP is intended for testing and cannot deliver verification emails to arbitrary player addresses.
- Test offline failures, account isolation, and optimistic-concurrency handling on two devices. Backups are explicit rather than automatic; failures preserve local data.
- Test first login, cross-device conflict, app restart, authentication expiry, loss of internet and existing local save migration.
- Test SQL row-level security with two accounts in a non-production project. Never deploy this untested migration against a live player database.

References: https://supabase.com/docs/guides/auth/passwords ; https://supabase.com/docs/guides/database/postgres/row-level-security ; https://supabase.com/docs/guides/getting-started/api-keys
