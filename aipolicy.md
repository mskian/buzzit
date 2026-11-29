# AI Usage Policy

**Last updated:** November 29, 2026

**buzzit** was built with the assistance of **AI** under human direction, review, and real-device testing. This policy explains transparently how AI was used during development and what it means for users and contributors.

## 1. How AI Was Used
* **Code Generation & Iteration:** Assisted in writing and refactoring Kotlin, Jetpack Compose (Material 3 Expressive UI), SQLite storage, notification scheduling, and Gadgetbridge Intent API integration.
* **Debugging & Refinement:** Assisted in resolving Gradle/Kotlin build issues, UI alignment adjustments, input validation, and Android 16 (SDK 36) compatibility.
* **Documentation:** Assisted in drafting project documentation, setup guides, and policies.

## 2. Human Oversight & Testing
* Every feature, design goal, permission restriction, and privacy boundary was specified, reviewed, and iterated by the project maintainer.
* Builds were verified through automated GitHub Actions checks (Kotlin compilation, SDK 36/R8 checks, and Android Lint) and tested on real Android hardware with Gadgetbridge.

## 3. No AI Runs Inside the App
* Although AI helped build the codebase, **buzzit itself contains zero AI models, zero AI SDKs, and zero cloud connections**.
* The app has **no internet permission** and runs 100% offline. Your alerts, watch settings, and usage data are never sent to AI or any third-party service.

## 4. Open Source License & Responsibility
* All code in this repository is published under the **GNU General Public License v3.0** ([LICENSE](LICENSE)).
* Because AI-assisted code can occasionally contain edge-case bugs, please report any issues or security concerns via [GitHub Issues](https://github.com/mskian/buzzit/issues) or [Security Advisories](https://github.com/mskian/buzzit/security/advisories/new).

## 5. Contributor Guideline
* Contributors are welcome to use AI coding assistants, provided all submitted code is manually reviewed, follows the app's offline and minimal-permission principles, and passes build and lint checks.
