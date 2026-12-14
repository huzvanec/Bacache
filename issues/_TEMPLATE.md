---
id: NNN
title: Krátký název
status: todo            # todo | in-progress | blocked | review | done
base_branch: master     # master | multischool
model_hint: sonnet      # model hlavní session, kterou spustí člověk: haiku (jednoduché, jednoznačné) | sonnet
depends_on: []          # např. [001, 002]
---

## Kontext
Proč to děláme. Odkazy na relevantní soubory a místa v kódu, které si má agent přečíst.

## Cíl
1–3 věty: jaký má být stav po dokončení.

## Rozsah
Které soubory / moduly smí agent měnit nebo vytvořit. Cokoli dalšího je mimo rozsah.

## Mimo rozsah
Co výslovně nedělat (i když to vypadá jako logické pokračování).

## Postup / návrh řešení
Volitelné. Už daná rozhodnutí (tvar API, schéma, signatury) s důvodem. Kroky piš jen tam, kde záleží na pořadí.

## Akceptační kritéria
- [ ] Ověřitelné body.

## Ověření
```bash
./gradlew :server:compileKotlin :server:compileMigratorKotlin --console=plain
pnpm -C web check && pnpm -C web lint && pnpm -C web build
```
Známé chyby na base větvi: –

## Report
<!-- vyplní agent podle issues/README.md -->
