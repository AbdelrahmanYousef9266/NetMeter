# NetMeter

NetMeter is an Android app for understanding your device's network activity, data usage, and the privacy-sensitive capabilities of installed apps. It works on the device: the information it reads stays on the device.

## Status

**Documentation phase.** There is no Android code yet. Requirements, architecture, security and privacy design, test strategy, and roadmap are in [docs/](docs/README.md).

## Principles

- **Local-first.** User activity data is processed on the device and is not uploaded.
- **Evidence over alarm.** Every finding explains its evidence and what that evidence does not prove. A permission is a capability, not proof of misuse.
- **No hidden monitoring, no tracking SDKs, minimal permissions.** The first version (V0.1) has no network permission at all.

## Platform

- Kotlin, Jetpack Compose, Material 3
- Android 10 (API 29) and later; targets API 36
- English only through V1.0

## Roadmap

V0.1 foundation → V0.2 network information → V0.3 live traffic → V0.4 history → V0.5 app security and Privacy Monitor → V0.6 network security → V0.7 detection engine and alerts → V0.8 optional VPN monitoring → V0.9 baseline and notifications → V0.95 release candidate → V1.0 Google Play release. Details are in the [Development Roadmap](docs/07-release/roadmap.md).

## License

Not yet decided (OD-012 in the [Open Decisions log](docs/07-release/open-decisions.md)).
