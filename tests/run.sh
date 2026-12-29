#!/usr/bin/env sh
set -eu
cd "$(dirname "$0")/.."
OUT=$(mktemp -d)
trap 'rm -rf "$OUT"' EXIT
javac -encoding UTF-8 -d "$OUT" app/src/main/java/com/infend/gctuneadb/SettingTransaction.java tests/SettingTransactionTest.java
java -cp "$OUT" com.infend.gctuneadb.SettingTransactionTest
