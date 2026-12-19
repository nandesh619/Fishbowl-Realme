#!/usr/bin/env bash
set -euo pipefail
# Convenience entry point for the workflow's pinned Termux package-builder.
# The actual package build is intentionally performed inside the official Docker builder.
echo "Run .github/workflows/aria2-android-arm64.yml with workflow_dispatch."
