# AGENTS.md

Instructions for any AI coding agent working in this repository.

1. **Read [`HANDOFF.md`](HANDOFF.md) first, completely.** It holds:
   - the build setup;
   - the architecture;
   - the module inventory with status;
   - the known weaknesses;
   - the rules;
   - the backlog;
   - the plan.
2. **Build:** `./gradlew build` needs JDK 25. It must pass before every push.
3. **Rules** (details in HANDOFF.md §5):
   - **Legit client only.** No cheats.
   - UI text in **German**; code, comments and commits in English.
   - Mod and setting ids never change, because they are config keys.
   - Mixins:
     - live in `maxim.training.client.mixin`;
     - are listed alphabetically in `maximtraining.client.mixins.json`;
     - use handlers named `maximtraining$<what>`;
     - prefer MixinExtras;
     - never use `@Overwrite`;
     - keep `"defaultRequire": 1`.
   - Draw with `ui/Gfx` and `ui/Ui` in `dp` units, with colours from `ui/Theme`.
   - Run `python3 tools/glyphcheck.py .` after changing UI strings.
   - The repo is **public**: no secrets, no personal data, no chat logs.
4. **Test in game:**
   - `tools/devtest/run-client-xvfb.sh` starts the client headless.
   - `tools/devtest/shot.sh <name>` takes a screenshot.
   - Shift_R opens the hub.
5. **Keep HANDOFF.md up to date:** status table §3, weaknesses §4, backlog §7.
