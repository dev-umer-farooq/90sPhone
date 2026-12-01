# Security policy

90sPhone locks a phone that a child uses, so a way around the lock is a security problem.

## Reporting a vulnerability

Please **do not open a public issue**. Use GitHub's private reporting instead:
**Security → Report a vulnerability** on this repository. Include the phone model, the
Android version, and the steps a child (or anyone without the PIN) could take.

You can expect a first reply within a week. Fixes go into the next release and are noted in
the [changelog](CHANGELOG.md).

## Scope

In scope: leaving kid mode without the PIN, opening apps or settings that were not allowed,
reaching the network, reading the family's recordings from outside the app.

Out of scope: anything that needs the computer with USB debugging already allowed (that is
the documented way out), or a phone that is rooted.

## Supported versions

Only the latest release receives fixes.
