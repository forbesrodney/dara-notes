#!/usr/bin/env bash

# reset dara-notes-demo repo to staged condition

gh api -X PATCH repos/forbesrodney/dara-notes-demo/git/refs/heads/main -f sha=9f2ddc6f1e2eba199182b51c38c4360f3f6c659d -F force=true
