# Security

Found a leak or a hole? Don't open an issue, everyone can read those. [Report it privately](https://github.com/forenick/Surveyor/security/advisories/new) or send a Discord DM to @forenick.

This is for the mod, its server (api.surveyormod.com) and the website (surveyormod.com). For example:

- the mod sends something it shouldn't, or saves something private
- you can log in as someone else, or change their cosmetics
- a jar that says it's Surveyor but isn't from here

Say which version you have, and how to make it happen. Please keep it to yourself until there's a fix.

Fixes go in the newest release, older versions don't get them.

## Check your jar

Only download Surveyor from [Releases](https://github.com/forenick/Surveyor/releases). The newest ones list the SHA-256 of their jars. With the [GitHub CLI](https://cli.github.com) you can also check that GitHub built a newer jar from this code:

```
gh attestation verify <the jar> --repo forenick/Surveyor
```
