## Summary
Describe what changed and why.

## Checklist
- [ ] Game engines remain independent from UI and Firebase layers
- [ ] Touch targets are at least `48.dp` and icons/images have meaningful `contentDescription`
- [ ] No hardcoded secrets, keystores, or `local.properties` committed
- [ ] `./gradlew :app:testDebugUnitTest --no-daemon` passes
- [ ] `./gradlew :app:assembleDebug --no-daemon` passes
- [ ] `node --test server-arbiter/arbiter.test.mjs` passes (if rules/multiplayer touched)
