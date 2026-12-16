# Counting with a Bluetooth ring on a black screen

## Why

Pressing the Garmin watch buttons needs the other hand, which breaks the knitting position. A cheap Bluetooth
"scroll ring" (tested model: ZL-03) is pressed with the thumb of the hand that wears it. The phone should lie
next to the knitter, look off and save battery, and still count every ring press.

## What the ring sends

It has no key mode. Android sees it as an external input device, and every button fakes a finger (a stylus touch:
down, moves, up). As recorded in the app, with the ring worn on the finger:

| Button | Fake touch |
| --- | --- |
| Up | swipe **down** over about 70 % of the height |
| Down | swipe **up** over about 70 % of the height |
| Middle | short tap without moving |
| Left, Right | sideways or vertical swipes, not consistent between recordings |

The very first recording, with `getevent`, had Up and Down the other way round, probably because the ring was held
differently. The app goes by the recordings made while wearing it.

`dumpsys input` lists the ring as a touchpad ("POINTER" mode), but the app still receives plain touches. Capturing
the pointer (`requestPointerCapture`) does not help: Android then switches the ring off and nothing arrives.

Fake touches only reach the app in the foreground with the screen on, so "screen off" is a black screen with
the screen kept on. The phone (S22) has an OLED display, where black costs next to no power.

## Approaches

1. **Black counting screen in the app (picked).** Works with this ring as it is, no extra apps.
2. Read the ring's raw input through Shizuku with the screen really off. Needs a helper app restarted after
   every reboot, and it is unknown whether the ring's input arrives with the screen off.
3. Other hardware that sends media keys. Would work with the screen locked, but means buying and testing more
   devices.
   Reprogramming the ring was ruled out: fixed firmware, no tools.

## Design

- **Opening it:** a ring icon in the top bar of the *In progress* tab opens the black counting screen. It fills
  the whole screen (system bars hidden) and keeps the phone awake while open.
- **Ring buttons**, recognised as touches from an external input device and classified by the direction of the
  stroke:
  - Up (a swipe down): +1 on the current step. Down (a swipe up): −1.
  - Middle (a tap): briefly show the count, no change.
  - Left and Right: ignored.
- A ring press counts exactly like a watch tap: the current step of the most recent in-progress project, the
  same tap sizes, and counting back from the start of a step continues on the previous one.
- **Feedback:** after each press the project and step name and the count fade in dimly for about 2 seconds,
  then the screen is black again. For a pattern step (and shaping every few rounds) the big number is the row,
  with the repeats below it, as on the watch. A short buzz on each count, a longer one when a step reaches its
  target.
- **Own fingers:** touches from the phone's own screen do nothing, except a double-tap, which shows the count
  like Middle. Back (gesture or button) leaves the screen.
- When nothing is in progress, the screen shows a dim "nothing to count" on each press.

## Non-goals

- Counting with the screen really off or locked.
- Ring support on the normal screens; there a ring press still scrolls like a finger.
- Choosing which step or counter to work on from the ring.

## Left to the builder

- The swipe threshold and how to tell a tap from a swipe (the ring's strokes are long and straight, so a
  generous threshold works).
- On Android before 10 there is no way to ask whether a device is external; the ring is simply not supported
  there (the app's own phone runs Android 16).
- Text sizes, the dim color and the icon.
