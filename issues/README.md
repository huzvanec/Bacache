# Issues – workflow

Každé zadání je jeden soubor `issues/NNN-kratky-popis.md` (např. `003-podman-db.md`). Píše je člověk, ty je zpracováváš.
Šablona je v `issues/_TEMPLATE.md`.

## Stavy (`status` ve frontmatteru)

| Status | Kdo nastavuje | Význam |
|---|---|---|
| `todo` | člověk | Připraveno ke zpracování. |
| `in-progress` | agent | Pracuješ na tom. |
| `blocked` | agent | Nemůžeš pokračovat bez odpovědi člověka. Otázky jsou v reportu. |
| `review` | agent | Hotovo, čeká na kontrolu člověkem. |
| `done` | člověk | Zkontrolováno a mergnuto. |

## Postup

1. Když ti člověk neřekne konkrétní issue, vezmi `todo` s nejnižším číslem, jehož `depends_on` jsou všechny `done`.
2. Přečti celé issue a všechny soubory uvedené v „Kontext“. Nastav `status: in-progress`.
3. Vytvoř větev `agent/NNN-kratky-popis` z větve uvedené v `base_branch`.
4. Spusť příkazy ze sekce „Ověření“ **před** změnami a zapamatuj si výsledek (baseline).
5. Implementuj – sám, nebo přes subagenty (viz „Workflow s issues a delegace“ v `CLAUDE.md`). Jen v rozsahu issue.
6. Spusť „Ověření“ znovu. Nesmí přibýt žádná chyba oproti baseline.
7. Nech `reviewer` zkontrolovat diff (`git diff <base_branch>...HEAD`) proti issue. Blokující výhrady oprav.
8. Vyplň sekci `## Report`, nastav `status: review` a commitni vše na agentní větev.

## Kdy přejít do `blocked`

- Zadání si odporuje, nebo neodpovídá skutečnému stavu kódu (soubor neexistuje, funkce vypadá jinak, než issue popisuje).
- Splnění by vyžadovalo udělat něco ze seznamu „Co nikdy nedělej“ v `CLAUDE.md` nebo zasáhnout mimo „Rozsah“.
- Je víc rozumných řešení a issue neříká, které zvolit, a volba by byla těžko vratná (schéma DB, tvar API, UX).

V tom případě **neimprovizuj**: zapiš konkrétní otázky do reportu (s variantami, které vidíš), nastav `blocked`,
commitni dosavadní rozpracovanou práci (pokud nějaká je) a skonči. Drobné nejasnosti s jasně nejrozumnějším řešením
rozhodni sám a uveď je v reportu v „Rozhodnutí“.

## Formát reportu

Report se píše na konec souboru issue pod `## Report`:

```markdown
## Report

**Výsledek:** hotovo | částečně | blokováno
**Větev:** agent/NNN-kratky-popis (commity: abc1234, def5678)

### Co jsem udělal
- Stručně po bodech, s odkazy na soubory.

### Ověření
- `příkaz` → výsledek (OK / počet chyb; baseline vs. teď)

### Rozhodnutí
- Co jsem musel rozhodnout sám a proč.

### Neověřeno
- Co nešlo ověřit staticky a musí otestovat člověk (chování za běhu, UI, migrace proti DB).

### Otázky / poznámky
- Otázky pro člověka, nalezené problémy mimo rozsah (neopravené).
```
