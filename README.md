# Castaway (Android-2D-Game)

A small top view survival game for Android in the style of RPG Maker 2000. It is written in Kotlin with no game engine.

## How to play

You wake up on the beach of an unknown island, a new one for every game. Survive as many days as you can.

- The pad on the left walks. **A** uses whatever is in front of you: chop trees, break rocks, pick berries, hunt rabbits, fight.
- **Bag** is for eating and for making an axe, a sword, a campfire or a wall. After you have placed a campfire or a wall, a small button above **A** places another one.
- Use a burning campfire with **A** to roast raw meat, or to add wood.
- Zombies come at night and stay away from fire, but they dare to come closer as the days pass. They break walls and burn in daylight.
- The game saves itself when you leave it. When you die, the saved game is gone and only your best day is kept.

## Where things are

In `app/src/main/java/com/example/mygame`:

- `Survival.kt`: all rules and numbers, such as damage, prices and the length of a day.
- `Island.kt`: makes the map.
- `IslandView.kt`, `Art.kt`: draw the map, characters, text and windows.
- `MenuScene.kt`, `PlayScene.kt`, `Controls.kt`, `Choices.kt`: the screens, touch controls and menus.
- `GameView.kt`: the game loop. It draws everything on a small picture and enlarges it, which gives the big pixels.

The pictures are in `app/src/main/res/drawable-nodpi`. Edit them in any pixel editor, or change and run `tools/make_art.py`, which draws them all again. They are original, not taken from RPG Maker.

## Build

Open the folder in Android Studio and press Run, or with the Android SDK installed:

```
./gradlew assembleDebug
```

The app is written to `app/build/outputs/apk/debug/app-debug.apk`. It needs Android 8.0 or newer.

## Test

```
./gradlew testDebugUnitTest
```

This checks the rules and also puts a picture of every screen in `app/build/screens`.
