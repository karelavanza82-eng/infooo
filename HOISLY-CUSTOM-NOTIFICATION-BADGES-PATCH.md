# Hoisly Custom Notification Badges

- Adds `Custom` as a fourth badge mode; existing Off, Number, and Dot modes remain available.
- Adds a per-installed-app editor under Settings > Icons > Notification Badges.
- Custom values are stored locally per package/profile and survive app/launcher restarts.
- Clearing a field removes the override and returns that app to its actual notification total.
- Custom values are visual launcher badge overrides only; they do not alter notifications inside the source app.
- Existing `IconBadge` drawing, typography, font weight, text sizing, badge geometry, and number formatting were not modified.
- Custom overrides are active only while Custom badge mode is selected.

Build verification: Gradle compilation could not be run in this environment because the Gradle distribution was not cached and outbound network access was unavailable.
