# The iPhone app

Prepared 26 December 2026. The workflow `.github/workflows/iphone.yml` has never run: it needs the project on GitHub, and a Mac.

It makes `Almanac-unsigned.ipa`, the iPhone app without a signature. An iPhone doesn't accept it like that. A tool signs it with an
Apple Account while installing it.

## What the iPhone app can't do yet

| | Android | iPhone |
|---|---|---|
| Stories, topics, interests, story pictures, reading offline | Yes | Same shared code |
| Reads from Firebase Hosting | Yes | Yes, since this change. Before, it asked `localhost` and found nothing |
| Listening, player bar, lock screen controls | Yes | No. There is no player, so the buttons are hidden |
| Breaking alerts | Yes | No. The last welcome step and the switch in Settings are there, but do nothing |
| Home screen widgets | Four | None. They must be written again in Swift. The welcome step is left out |
| Swipe back from the edge | Yes | No. Every screen has its own button |
| The sample edition for trying it without internet | Test build only | No |

## What a build costs

- A Mac costs "$0.062" a minute, a Linux computer "$0.006" ([prices][price]). So one Mac minute uses as much as about 10 Linux minutes.
- The free allowance is "$12 USD" a month for all private repositories together ([billing][billing]).
- A build is guessed to take 15 to 30 minutes. That is $0.93 to $1.86, or 155 to 310 of the 2,000 free Linux minutes.
- The daily story build needs $2.90 to $5.80 a month with 3 stories. What is left is enough for about 3 to 9 iPhone builds a month.
- It stops itself after 45 minutes ($2.79). Without a card on the account, GitHub stops the runs instead of charging. The daily story build
  would then stop too, until the next month.

## Making a build

The project must be on GitHub, with this file on its main branch. Then: Actions, iPhone app, Run workflow. The finished run has
`Almanac-unsigned-ipa` at the bottom, for 7 days. No key or secret is needed.

## Putting it on an iPhone

It needs iOS 18.2 or newer (`IPHONEOS_DEPLOYMENT_TARGET`).

**With a free Apple Account**

- [SideStore][sidestore] can be set up from Fedora, with a program called iloader and a USB cable. Sideloadly works too, but only on Windows and Mac.
- The app stops opening after 7 days unless it is refreshed. SideStore does that on the phone, with its own VPN app switched on.
- At most 3 such apps at a time, and SideStore is one of them ([Apple][free], [SideStore][faq]).
- Developer Mode may have to be switched on in Settings, Privacy & Security.
- Push notifications aren't possible with a free account. App groups, which widgets need, and background sound are ([Apple][can]).
- These tools aren't from Apple and ask for the Apple Account's password. Better use a second Apple Account made for this.

**With the paid Apple Developer Program**, $99 a year ([Apple][paid]): alerts, TestFlight for testers, and the App Store.

[price]: https://docs.github.com/en/billing/reference/actions-runner-pricing
[billing]: https://docs.github.com/en/billing/concepts/product-billing/github-actions
[sidestore]: https://docs.sidestore.io/docs/installation/prerequisites
[faq]: https://docs.sidestore.io/docs/faq
[free]: https://developer.apple.com/support/compare-memberships/
[can]: https://developer.apple.com/help/account/reference/supported-capabilities-ios
[paid]: https://developer.apple.com/programs/
