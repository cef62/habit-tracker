# 0001. Reuse Tillroll's agent and git setup, with decisions recorded in the repository

- Status: accepted
- Date: 2026-12-26
- Step: 0

## Context

The owner asked to reuse the agent and git setup of their Tillroll repository. Work is done by agents that start
without each other's memory, so decisions and mistakes must live in the repository.

## Options considered

1. Copy everything from Tillroll, including its release pipeline and product documents.
2. Copy the agent rules, the knowledge system and the pull request flow; add build-dependent parts with the scaffold.

## Decision

Option 2. Taken over: the agent rule files and their mirrors for other tools, the plugin settings, the ADR, context
and learnings structure with its shape check, the pull request template with a required Retro section, conventional
squash-merged pull requests, and the adversarial review rules. Left out: Tillroll's receipt data checks, its database
device tests, its product ADRs, and its tag-driven release pipeline.

## Consequences

Someone who knows Tillroll can work here without learning a new process. The build, test and lint parts of
`scripts/gate.sh`, the CI build workflow and Gradle updates in Dependabot arrive with the app scaffold.
