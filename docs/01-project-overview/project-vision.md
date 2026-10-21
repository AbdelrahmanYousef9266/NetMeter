# Project Vision

> **Status:** Draft · **Owner:** Abdelrahman (sole developer) · **Last updated:** 2026-10-04
>
> *Named NetMeter until 0.95.0 (renamed NetLucid in 0.95.1, OD-013, 2026-10-21).*

## Vision statement

NetLucid helps Android users understand what their device and its apps are doing on the network, and which apps hold privacy-sensitive capabilities, **without sending any of that information off the device** and **without overstating what the evidence shows**.

## Problem

- Android exposes network, traffic, and app-capability information in scattered system screens that most users never find.
- Users who suspect misuse of their device (unexpected data use, an app they do not recognise, fear of being "listened to") have few tools that are both understandable and honest. Many consumer "security" apps use alarmist language and upload device data to vendor servers.
- Android deliberately limits what one app can observe about another. A trustworthy tool must work within those limits and say clearly what it cannot see. See [Android Platform Constraints](../03-architecture/android-platform-constraints.md).

## Product principles

1. **Local-first.** Analysis runs on the device. User activity data does not leave the device by default. See [Privacy Architecture](../04-security-privacy/privacy-architecture.md).
2. **Evidence over alarm.** Every finding states its classification, its evidence level, why it was classified that way, and what it does *not* prove. A permission is a capability, not proof of misuse. See the [Finding model](../03-architecture/component-architecture.md#finding-model).
3. **No hidden monitoring.** Any monitoring NetLucid performs is started by the user and is visible while it runs.
4. **Minimal permissions.** Each permission is requested only by the version and feature that needs it, with an explanation. See [Permissions Strategy](../04-security-privacy/permissions-strategy.md).
5. **Honest availability.** Features that do not exist yet are shown as planned. NetLucid never displays simulated scores, results, or alerts.

## What success looks like at V1.0

- A user can see current network details, device and per-app data usage, usage history, an app capability inventory, Wi-Fi/LAN security observations, and explained findings, all processed on the device.
- The published app's Google Play Data Safety declaration states that no user data is collected or shared.
- Findings are trusted because they are explained and rarely wrong. Measurable goals are in [Goals and Non-Goals](goals-and-non-goals.md).

## Related documents

- [Scope](scope.md)
- [Goals and Non-Goals](goals-and-non-goals.md)
- [Stakeholders and Target Users](stakeholders.md)
- [Development Roadmap](../07-release/roadmap.md)
