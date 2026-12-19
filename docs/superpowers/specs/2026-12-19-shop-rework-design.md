# Shop rework: a real shop, and "My stuff" for what you wear

## Why
The Shop tab mixed things that aren't for sale (the cape picker, wear/off switches) with the items on sale,
so it didn't read as a shop. The owner chose option ก: split the tab in two.

## Approaches
- **ก (picked):** the Shop tab has two parts, "Shop" and "My stuff". Cape and wear/off move to My stuff.
- ข: move the cape to the Accounts page beside the skin (that page is about sign-in too).
- ค: move the cape to Profile (needs an Aqualis account, so people without one lose the cape).

## Design
- Left: the big 3D player (shared by both parts). Tapping a shop card tries it on.
- Header: "Shop" title, a two-way switch **Shop | My stuff**, coin balance.
- **Shop:** sign-in card (when signed out), "Today" with the countdown, category chips
  (All + the kinds on sale: Back, Hands, …), item cards. Each card: name, kind, price or "Free",
  and Buy / Get free / "Owned" (Owned links to My stuff). The free vampire gloves are a normal card
  priced Free. "Earn coins" and the account note stay at the bottom.
- **My stuff:** the Aqualis cape (presets + own picture) and owned items with Off / Wear and the
  mist-and-bats switch. With nothing owned: a short line and a "Go to the shop" button.
- Same blue/black theme. No server or database change.

## Left to the builder
Card sizes, exact wording, animation.
