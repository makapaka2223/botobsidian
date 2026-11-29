# ObsidianBot 2.0 (Fabric 1.21.4) - BEZ Baritone

## Co robi
Farma obsydianu z portalu:
1. Bot stoi na HOME w overworldzie i idzie nagrana trasa do portalu.
2. Wchodzi do Netheru - gra generuje tam nowy portal z obsydianu.
3. Bot rozkopuje caly portal (rame) i zbiera obsydian z ziemi.
4. Wysyla `/home` i wraca na HOME.
5. Gdy uzbiera ustawiona liczbe stackow - odklada obsydian do skrzynki przy HOME.
6. Petla od nowa.

## Potrzebne
- Minecraft 1.21.4 + Fabric Loader + **Fabric API**. Zadnego Baritone.
- JDK 21 do zbudowania moda.

## Budowanie
    gradle wrapper --gradle-version 8.12     (jednorazowo)
    ./gradlew build        (Windows: gradlew.bat build)
Plik: `build/libs/obsidianbot-2.0.0.jar` -> do folderu `mods`.
Numery wersji sprawdz na https://fabricmc.net/develop i wpisz w `gradle.properties`.

## Konfiguracja w grze (klawisz K)
1. **HOME**: wpisz `/home`, nie ruszaj sie i kliknij "Ustaw HOME". Skrzynia ma byc w zasiegu reki (do ~4 blokow).
2. **SKRZYNIA**: spojrz na skrzynie/beczke i kliknij "Ustaw SKRZYNKE".
3. **TRASA**: stan na HOME, kliknij "NAGRAJ trase", przejdz normalnie do portalu i **stan w srodku portalu**.
   Otworz menu (K) i kliknij "ZAKONCZ nagrywanie". Trase mozesz nagrac ponownie w kazdej chwili.
4. **Ikona/blok**: pole tekstowe z ID bloku (domyslnie minecraft:obsidian).
5. **Prog**: przyciski - / +.
6. **START/STOP**: w menu albo klawisz **J**.

## Wymagania
- Diamentowy/netherytowy kilof **na pasku (sloty 1-9)**, najlepiej Efficiency + Unbreaking/Mending.
- Wolne miejsce w ekwipunku.

## Zabezpieczenia
- HP < 4 serca lub inny gracz w promieniu 48 blokow -> stop i wyjscie z serwera (mozna wylaczyc w menu).
- Brak kilofa, pelna skrzynka, brak dzialania /home, portal nie dziala -> stop.
- W Netherze bot nie wchodzi na kraw. bez gruntu i do lawy podczas zbierania dropu; nie kopie bloku pod soba, jesli pod nim jest pustka/lawa.

## Ograniczenia (uczciwie)
- Bez Baritone bot nie szuka drogi - dlatego trasa jest nagrywana. Jesli ktos postawi blok na trasie, bot sie zablokuje (timeout zatrzyma go).
- W Netherze bot kopie tylko to, co jest w zasiegu reki od miejsca przybycia.
- To kod pisany bez mozliwosci uruchomienia w grze - przy pierwszym buildzie moga wyjsc drobne bledy.
- Sprawdz regulamin anarchia.gg dotyczacy botow/AFK.

## Gotowy .jar bez instalowania czegokolwiek (GitHub Actions)
1. Załóż konto na github.com i utwórz nowe repozytorium (np. "obsidianbot").
2. Wrzuć do niego zawartość tego folderu (przycisk "Add file" -> "Upload files"; przeciągnij WSZYSTKO,
   razem z ukrytym folderem `.github`).
3. Wejdź w zakładkę **Actions** -> workflow "build" -> poczekaj ok. 2-3 minuty na zielony znaczek.
4. Wejdź w ukończony przebieg i na dole pobierz **ObsidianBot-jar** (zip z plikiem .jar w środku).
Jeśli build się wywali, kliknij go i skopiuj czerwony błąd - da się go poprawić.
