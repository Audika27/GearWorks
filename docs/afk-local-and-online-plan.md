# GearWorks local progress and online plan

## Current behavior

- The visible island and foreground hero are independent of the background AFK job.
- Selecting Collect Material or Hunt changes only the job. Selecting a destination changes the visible zone through the teleport animation.
- Collect Material remembers Forest or Mining when chosen. If chosen from Monster, it keeps the previous material destination.
- OFF settles the previous job and stops future AFK earnings. It does not prevent foreground play in the selected zone.
- Local progress is checkpointed every five seconds and durably saved on focus selection and Activity pause. App restart settles elapsed wall-clock time once; no continuous Android background service is needed.
- Forest AFK: 3 wood / 15 seconds. Mining AFK: 3 iron ore + 1 stone / 12 seconds. Hunt AFK: 25 EXP / 10 seconds. Equipment tiers divide these intervals by their power (wood 1, stone 2, iron 3, gold 4).
- Remainders are retained between checkpoints; selecting the same job does not discard partial progress. Backward clock movement grants no additional reward.
- LocalGameStore persists stats, material inventory, equipment inventory, equipped items, AFK ledger, and the last visible zone.
- CharacterAnimations shares one LibGDX atlas across Forest, Mining and Monster. Hero preview uses the same generated source frames. Craft completion adds equipment to Hero inventory.

## Boundaries and limitations

This is local-only save data and local wall-clock accounting. It is not an authoritative online economy and is not intended to prevent clock/save modification. Clearing app data removes local progress. Factory crafting and machine upgrade sessions remain separate from the AFK ledger.

## Later online phase (not implemented)

Recommended starting point: Supabase PostgreSQL + Auth + server functions; Realtime for chat. Keep animation, movement and island effects client-side. Never publish positions every render frame for this idle game.

1. Account and cloud save migration; stable server equipment IDs.
2. Server-owned AFK job start/stop/claim, validated equipment snapshots, server timestamps, and idempotent claims inside a transaction.
3. Seasonal EXP leaderboard: paginated top 100 and the player's own rank; refresh on open rather than every second.
4. Global chat: latest 50 messages, pagination, cooldown, report/mute, server validation, and realtime connection only while needed.

Protect economy tables with row-level security. Clients request actions; the server calculates rewards and writes ranked progress. No production online/database connection is present in this change.

References:
- https://supabase.com/docs/guides/getting-started/the-supabase-way-to-build
- https://supabase.com/docs/guides/database/secure-data
- https://supabase.com/docs/guides/realtime/broadcast
