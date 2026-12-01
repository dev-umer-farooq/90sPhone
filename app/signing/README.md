# Shared signing key

`90sphone.jks` signs every build of 90sPhone: the ones on the Releases page, the ones GitHub
builds automatically, and the ones you build yourself with `scripts/build.sh`.

Android only installs an update when it is signed with the same key as the app already on the
phone. Without a shared key, every computer signs with its own random key, so you could not
switch from a downloaded release to your own build (or update to the next release) without
uninstalling first, and uninstalling loses the PIN, recordings and settings.

The key and its password (`90sphone`) are public on purpose, like Android's own debug key.
That is a fair trade for this app: installing anything on the phone already needs either the
parent's computer with USB debugging allowed or the phone unlocked in the parent's hands, so a
public key gives nobody a way in they did not already have.

If you publish your own fork as a separate app, change `applicationId` in `app/build.gradle`
and make your own key.
