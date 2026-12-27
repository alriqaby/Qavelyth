#!/usr/bin/env bash
# Run once, in a GitHub Codespace terminal: bash tools/make_signing_key.sh
# Creates the release signing key and stores it in this repository's GitHub Secrets.
# The password is typed here only. It is never printed, committed or sent anywhere else.
set -euo pipefail

REPO=alriqaby/Qavelyth
ALIAS=qavelyth
KEY="$(cd "$(dirname "$0")/.." && pwd)/qavelyth-release.jks"

command -v keytool >/dev/null || { echo "keytool was not found (Java is missing)."; exit 1; }

# The token a Codespace starts with may not write secrets, so sign in as yourself.
unset GITHUB_TOKEN GH_TOKEN
gh auth status -h github.com >/dev/null 2>&1 || gh auth login -h github.com -p https -w

secrets=$(gh secret list -R "$REPO")
if grep -q '^SIGNING_KEYSTORE_BASE64' <<<"$secrets"; then
  echo "A signing key is already stored. Replacing it would break updates, so nothing was changed."
  exit 1
fi

if [ -f "$KEY" ]; then
  echo "Using the key file that already exists."
  read -rsp "Type its password: " PASS; echo
else
  while true; do
    read -rsp "Choose a password (8 characters or more, typing stays hidden): " PASS; echo
    read -rsp "Type it again: " AGAIN; echo
    [ "$PASS" = "$AGAIN" ] && [ "${#PASS}" -ge 8 ] && break
    echo "They differ or are too short. Try again."
  done
fi
export PASS

if [ ! -f "$KEY" ]; then
  keytool -genkeypair -keystore "$KEY" -storetype PKCS12 -alias "$ALIAS" -keyalg RSA -keysize 4096 \
    -validity 10000 -dname "CN=Qavelyth" -storepass:env PASS -keypass:env PASS
fi
keytool -list -keystore "$KEY" -alias "$ALIAS" -storepass:env PASS >/dev/null \
  || { echo "Wrong password for the existing key file."; exit 1; }

printf %s "$PASS" | gh secret set SIGNING_STORE_PASSWORD -R "$REPO"
printf %s "$PASS" | gh secret set SIGNING_KEY_PASSWORD -R "$REPO"
printf %s "$ALIAS" | gh secret set SIGNING_KEY_ALIAS -R "$REPO"
# Last, because the build and the check above treat this one as "the key is in place".
base64 -w0 "$KEY" | gh secret set SIGNING_KEYSTORE_BASE64 -R "$REPO"
gh auth logout -h github.com >/dev/null 2>&1 || true

echo
echo "DONE. Four secrets are stored."
echo "Now download the file qavelyth-release.jks to your phone and keep it with the password."
echo "If both are lost, installed copies can never be updated again."
