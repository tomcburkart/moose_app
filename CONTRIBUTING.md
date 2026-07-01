# Contributing to Moose

Thanks for your interest in contributing.

## Development Setup

1. Install Android Studio and JDK 17.
2. Clone this repository.
3. Open the project in Android Studio and sync Gradle.
4. Run checks:

```bash
./gradlew testDebug
./gradlew lintDebug
```

## Branches and Pull Requests

- Create a feature branch from `main`.
- Keep pull requests focused and small.
- Include a short summary of what changed and why.
- Link related issues when applicable.

## Code Style

- Follow Kotlin official style.
- Keep UI composables focused and reusable.
- Prefer clear naming over comments.
- Avoid unrelated formatting-only changes.

## Testing Expectations

- Add or update unit tests for changed behavior when practical.
- Ensure `testDebug` and `lintDebug` pass before requesting review.

## Commit Messages

Use concise, descriptive commit messages, for example:

- `feat: add shared limit group validation`
- `fix: handle package removal cleanup`
- `docs: improve setup section`

## Security

Do not include secrets, API keys, keystores, or personal machine paths in commits.
Report vulnerabilities using the process in [SECURITY.md](SECURITY.md).
