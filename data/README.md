# Live data

Every installed Surveyor downloads these files from the `main` branch, so a change here reaches players without a new release.

| File | What it is | Fetched |
|---|---|---|
| [`badges.json`](../badges.json) in the repo root | who gets a badge next to their name | once per start |
| `upgrades-3.json` | the upgrades on the Progression tab: their stats, where they count and how to buy them | once a day |
| `upgrades-1.json`, `upgrades-2.json` | the same in older formats, for older versions that still fetch them | once a day |

The number in `upgrades-N.json` is its format. A jar only reads its own format, so a new format gets a new file and the old ones stay.

Raise the `updated` or `built` date in a file with every change, or the mod keeps the copy it has.

The jar also holds a copy of `badges.json` and the newest upgrades, for when the download fails. The upgrade files are built by a script, so don't edit them by hand. Where the data comes from is in [NOTICE.md](../NOTICE.md).
