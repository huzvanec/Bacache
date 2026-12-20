# Changelog

## [Unreleased]

## v2.3.0 - 2026-12-21 

- feat: **Bacache je open source pod licencí AGPLv3**
- feat: **Tento changelog.**
- feat: Toast upozornění na novou verzi.
- feat: Toast obnovení stránky, když vyjde nový build webu.
- feat: Aktuální build v patičce.
- internal: Vite plugin validuje `CHANGELOG.md` a hlídá tagy bez verze a verze bez tagu.
- internal: CI builduje web s full git history.

## v2.2.0 - 2026-12-20

### Rozvrh

- feat: **Čára aktuálního času.**
- feat: **Stack souběžných hodin.**
  - Listování šipkami, klávesnicí nebo swipem.
- feat: **Zvláštní dny (svátky, ředitelská volna, prázdniny...).**
- feat: Týden značený jako Minulý / Tento / Příští.
- feat: Celé názvy skupin v detailu hodiny (tooltip).
- feat: Web si pamatuje poslední typ rozvrhu (třída / vyučující / místnost).
- fix: Pevné měřítko času (hodiny se nesmrskávají, rozvrh se více scrolluje).
- fix: Rozvrh, který se vejde, už nescrolluje do strany.
- fix: Stáří dat a dnešní den se aktualizují průběžně.
- fix: Tažení karet na dotyku se nezasekává.
- rework: Hover hodinu zesvětlí místo zvětšení (desktop).

### UI

- feat: **Nové mobilní UI.**
- feat: Nový výběr typu rozvrhu, dlouhé názvy škol se zalamují.
- feat: Větší a čitelnější chybové hlášky.
- feat: Vizuální overhaul přihlašovací stránky.
- fix: Safe area na iPhonu (výřez, zaoblené rohy).
- fix: Správný font pro nadpisy.
- fix: Kulaté rohy a rovnoměrný rámeček při animaci detailu hodin.
- perf: Plynulejší animace detailu hodiny (hlavně ve Firefoxu).

### Login

- fix: Google login nepadá při mírně rozjetých hodinách serveru.
- fix: Cookies fungují i bez Cookie Store API (starší Safari browsery).

## v2.1.0 - 2026-12-15

- feat: **Rozvrhy místností.**
- feat: Celé jméno vyučujícího a název místnosti ve výběru (desktop).
- feat: Název místnosti v detailu hodiny.

## v2.0.0 - 2026-12-15

> Multischool.

- feat: **Podpora více škol.**
  - Pamatuje si poslední školu a poslední třídu / vyučujícího pro každou školu.
- fix: Rychlé přepnutí školy nebo typu nezobrazí starý rozvrh.
- fix: Pád jednoho scheduled syncu nezastaví další.
- fix: Sync přiřadí rozvrh správné třídě, i když Bakaláři vrátí víc tříd.
- internal: Bakaláři credentials v conf souboru místo env.
- internal: Vítej, Claude
- internal: Lint v CI.
- internal: Dev DB kontejner zmigrován z Dockeru do Podmanu.
- internal: Renovate a build přes Google Maven mirror (kvůli 429 Too Many Requests).
- internal: JDK 25.

## v1.2.0 - 2026-10-03

- feat: **Rozvrhy vyučujících.**
- feat: Web si pamatuje si poslední třídu a vyučujícího.
- feat: Hodina jen pro část třídy má poloviční výšku.
- feat: Skupiny v detailu hodiny jsou čitelněji pod sebou.
- feat: Stáří dat i ve dnech.
- fix: Při chybě fallback na první položku rozvrhu.
- fix: Update webu už neodhlašuje.
- fix: Souběžné hodiny se stejným začátkem řazené od kratší.
- fix: Sync nepadá na entitách, které Bakaláři pošlou jednou s názvem a jednou bez.
- fix: Sync nepadá bez nastavených tříd.

## v1.1.1 - 2026-09-24

- security: Bezpečné auth cookies (HTTPS only, SameSite).
- fix: Překrývající se hodiny stejné skupiny vedle sebe, ne přes sebe.
- fix: Login ukáže výpadek serveru, hláška se vejde na mobil.
- fix: Lepší rozložení rozvrhu a detailu na mobilu, časové čáry neoverscrollují.
- fix: Skeleton při načítání profilu.
- fix: Šířka login tabů na mobilu.
- fix: Ořízlé **B** na mobilu
- fix: /baˈkæʃ/.
- fix: Přímé odkazy a reload stránek (SPA fallback).
- internal: Env examples.
- internal: CI.

## v1.1.0 - 2026-09-24

- feat: UI overhaul.

## v1.0.0 - 2026-09-09
- feat: První verze Bacache.
