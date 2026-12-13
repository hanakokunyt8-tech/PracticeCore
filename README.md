# PracticeCore (Paper 1.21+)

Lobby hotbar, queue menu, duels, parties, kit editor and settings menu.

## Build
Requires Java 21 and Maven.

    mvn package

The jar is created at `target/PracticeCore.jar`. Put it in your server's `plugins/` folder.
Change the `paper-api` version in `pom.xml` to match your Paper version.

## Setup (in game, as OP)
1. Stand in the lobby: `/practice setspawn`
2. For each arena, stand at each spawn point:
   `/practice setarena arena1 1` then `/practice setarena arena1 2`
3. Edit kits in `plugins/PracticeCore/config.yml`, then `/practice reload`

## Commands
- `/party create|invite|accept|leave|kick|list`
- `/duel <player> <kit>` and `/duel accept <player>`
- `/spawn`

## Not included
- Arena block reset (kits should not place/break blocks; building is blocked)
- 2v2 / party fights, ELO, stats, scoreboard (use the TAB plugin for the scoreboard and tab list)
