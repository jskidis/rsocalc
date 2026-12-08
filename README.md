# RSO Calc (Ride-Share Offer Calculator)

**RSO Calc** is a personal Android utility designed to evaluate incoming rideshare offers in real time using custom spatial zones, time-of-day profiles, and net-hourly calculations.

## Privacy & Local-First Data
All ride offer data, spatial polygons, and scoring profiles stay **100% local on your device**. Nothing is transmitted to external servers, third parties, or the author. Data collected on your phone belongs solely to you and can be exported locally for your own offline analysis.

## Platform & Modularity
* **Android Only:** Built natively for Android (`com.skidis.rsocalc`). There are no plans to port this application to iOS or other mobile operating systems.
* **Extensible Platform Support:** Currently implemented exclusively for **Lyft Driver**. Platform-specific accessibility parsing is decoupled from the core domain and scoring engine (`ARCHITECTURE.md`) so support for Uber or other gig platforms can be added cleanly with minimal scope impact.

## Project Status & Contributions
This is a personal side project maintained on a limited schedule. While I plan to add features and fix bugs over time, prioritization and timelines reflect my personal availability.

If my roadmap or turnaround time doesn't match what you need, you are welcome to open a Pull Request or fork the repository under the terms of the license to build your own enhancements.

## License
My goal is not to monetize this project, and individual drivers and small operators are free to use, modify, and share it. To prevent larger commercial entities from turning this work into a paid product without an agreement, this repository is licensed under the **PolyForm Small Business License 1.0.0** (see `LICENCE.md`).

In short, the license grants full rights to use, modify, and distribute the software to individuals and organizations with **fewer than 100 people** and **under $1,000,000 USD (2019 inflation-adjusted) in annual revenue**. Larger enterprises and commercial fleet operators require a separate commercial license.