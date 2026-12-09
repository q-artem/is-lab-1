#!/usr/bin/env bash
DIR="$(cd "$(dirname "$0")" && pwd)"
ssh -p 2222 s467205@helios.cs.ifmo.ru "psql -h pg -d studs -U s467205" < "$DIR/reset_db.sql"
