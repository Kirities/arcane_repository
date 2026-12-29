#!/usr/bin/env bash
# Run once with a repository administrator's GitHub CLI authorization.
set -eu
repo=Kirities/arcane_repository
gh repo edit "$repo" --description 'Link chests, search storage and sort items from a single arcane desk. A Fabric mod for Minecraft Java 1.20.1.' \
  --homepage "https://github.com/$repo/releases/latest" \
  --add-topic minecraft,fabric,minecraft-mod,inventory-management,storage,minecraft-1-20-1
gh api "repos/$repo" --jq '{description, homepage, topics}'
