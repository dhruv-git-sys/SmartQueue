# SmartQueue contributor notes

- Use Java 21, Spring Boot 3.4.x, Spring Cloud 2024.x and pinned frontend dependencies.
- Keep the gateway fully reactive; never block an event loop.
- Keep Redis rate state shared and atomic; never replace it with local memory.
- Do not expose client identities in metric labels or logs.
- Do not commit secrets. Development-only credentials belong in `.env` and must be documented.
- Record verified commands and actual outcomes in `docs/PROJECT_STATUS.md`.
