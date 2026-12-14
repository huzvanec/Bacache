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
2. Přečti celé issue a soubory uvedené v „Kontext“. Nastav `status: in-progress`.
3. Vytvoř větev `agent/NNN-kratky-popis` z větve uvedené v `base_branch`.
4. Implementuj v rozsahu issue (o subagentech viz „Práce na issue a subagenti“ v `CLAUDE.md`).
5. Spusť „Ověření“ z issue a oprav chyby, které jsi způsobil.
6. Nech `reviewer` jednou zkontrolovat diff proti issue (předej mu cestu k issue a `base_branch`). Blokující výhrady oprav.
7. Vyplň `## Report`, nastav `status: review` a commitni vše na agentní větev.

## Kdy přejít do `blocked`

- Zadání si odporuje, nebo neodpovídá skutečnému stavu kódu (soubor neexistuje, funkce vypadá jinak, než issue popisuje).
- Splnění by vyžadovalo porušit „Hranice“ v `CLAUDE.md` nebo zasáhnout mimo „Rozsah“.
- Je víc rozumných řešení, issue neříká, které zvolit, a volba by byla těžko vratná (schéma DB, tvar API, UX).
- Prostředí nefunguje tak, jak instrukce předpokládají (chybí nástroj, příkaz padá ještě před tvou změnou) a bez toho nejde issue dokončit.

V tom případě zapiš do reportu konkrétní otázky i s variantami, které vidíš, nastav `blocked`, commitni rozpracovanou
práci (pokud nějaká je) a skonči. Hádání by tu vedlo k práci, kterou člověk zahodí. Drobné nejasnosti, kde je jedno
řešení zjevně nejrozumnější, rozhodni sám a uveď je v „Rozhodnutí“. Zastaralé nebo rozporné instrukce v `CLAUDE.md`,
na které narazíš, zapiš do „Otázky / poznámky“.

## Formát reportu

Report se píše na konec souboru issue pod `## Report`. Prázdnou sekci vyplň „–“.

```markdown
## Report

**Výsledek:** hotovo | částečně | blokováno
**Větev:** agent/NNN-kratky-popis (commity: abc1234, def5678)

### Co jsem udělal
- Stručně po bodech, s odkazy na soubory.

### Ověření
- `příkaz` → výsledek (OK / počet chyb; u chyb, zda selhávaly už na base větvi)
- reviewer → bez blokujících výhrad / co bylo opraveno

### Rozhodnutí
- Co jsem musel rozhodnout sám a proč.

### Neověřeno
- Co nešlo ověřit staticky a musí otestovat člověk (chování za běhu, UI, migrace proti DB).

### Otázky / poznámky
- Otázky pro člověka, nalezené problémy mimo rozsah (neopravené), zastaralé instrukce.
```
