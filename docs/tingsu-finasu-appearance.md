# FinaSU appearance reference

The TingSu home-layout selector and advanced title image are adapted from
LyraVoid and the FinaSU contributors, revision
`caf6a41bf8fb9d577b9846daddf4735671ac73fb` (GPL-3.0, see [LICENSE](../LICENSE)).

Reference implementations in [FinaSU](https://github.com/LyraVoid/FinaSU):
`HomeLayoutStyle.kt`, the five `Home*Layout.kt` screens, and
`AdvancedTitleSettings.kt`.

TingSu reuses its own theme widgets, app wallpaper, sticker renderer, real
home state and existing actions. Existing preferences remain valid; TingSu's
original layout remains the default. The alternative layouts use FinaSU's layout
tokens. Monitoring uses basic Android device readings (battery, RAM and internal
storage), not FinaSU's detailed CPU history or module charts. The themes store,
FPT packages, per-surface wallpapers and multimedia settings are not included
in this home customization port.
