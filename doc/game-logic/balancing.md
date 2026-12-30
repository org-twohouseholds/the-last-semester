# Kampf-Balancing vom 30.12.2026

Basis ist develop bei `5015184`. Aus dem Repository-Stamm starten mit
`./gradlew :shared:test --tests '*BalanceSimulationTest' --rerun`.
Die JUnit-XML unter `shared/build/test-results/test/` enthält die Quoten.

## Aufbau

Pro Messung spielen alle 28 Paarungen mit je einem, zwei und drei Perks.
Je Stufe gibt es 100 zufällige Paare von Ausrüstungen pro Begegnung.
Die Figuren tauschen anschließend die Seiten, die Ausrüstung bleibt auf ihrer Seite.
Das ergibt 16.800 Kämpfe pro Messung. Seed 42 steuert die Verteilung,
Bot-Entscheidungen und Gleichstände beim Tempo. Beide Seiten wählen vor der Auflösung.
Kämpfe ohne Sieger nach 100 Zügen zählen separat und gehen nicht in die Siegquoten ein.

Die mittlere Spalte isoliert die geänderte Bot-Auswahl bei alten Kampfwerten.
Bots aktivieren Locking in früh und vermeiden wiederholtes Aktivieren.
Sie nutzen Energydrinks für teure Angriffe, die mehr als den doppelten Schaden
des aktuell stärksten verfügbaren Angriffs machen. Die letzte Spalte enthält
zusätzlich die neuen Werte und verhindert mehrfaches Heilen durch Locking in.

## Siegquoten in Prozent

| Figur | Ausgangswert | Nur Bot geändert | Gesamt | Änderung der Passive |
|---|---:|---:|---:|---|
| Hacker | 49,25 | 46,12 | 51,07 | Bonusenergie pro Zug 1 → 2 |
| Esoteric | 56,86 | 57,40 | 48,88 | Gegenschaden 5 → 3 |
| Bitter One | 53,17 | 54,53 | 51,10 | Heilung pro Zug 4 → 3 |
| Alcoholic | 59,51 | 62,74 | 46,00 | Heilung pro Angriff 6 → 3 |
| Ghost | 51,55 | 52,64 | 52,83 | Schaden pro Zug 4 → 3 |
| Sleeping Pill | 50,75 | 47,48 | 46,50 | Bonusenergie zu Beginn 4 → 9 |
| Sweet Grandma | 32,23 | 31,76 | 50,90 | Max-HP und Heilung pro Treffer 1 → 3 |
| Forever Student | 46,68 | 47,33 | 52,71 | unverändert, 20 Bonus-HP |

| Ausgerüsteter Perk | Ausgangswert | Nur Bot geändert | Gesamt | Änderung |
|---|---:|---:|---:|---|
| Copy & Paste | 70,08 | 67,57 | 57,60 | Schaden 30 → 24, Kosten 4 → 5 |
| Deadline Panic | 63,85 | 64,56 | 53,55 | Schaden 50 → 34, Kosten 8 → 9 |
| All-Nighter | 61,39 | 59,84 | 53,60 | Schaden 45 → 34, Kosten 7 → 8 |
| Mensa Special | 50,82 | 51,18 | 50,54 | Heilung 22 → 14 |
| Cheating a Test | 41,95 | 38,94 | 50,66 | Schaden 10 → 14, Kosten 2 → 3 |
| Power Nap | 37,92 | 36,98 | 49,48 | Schadensbonus 20 % → 40 % |
| Locking in | 38,46 | 37,42 | 45,37 | Kosten 6 → 3, Heilung 5 → 4, kein Stapeln |
| Devour Energy Drinks | 35,37 | 43,46 | 39,35 | Energie 5 → 9 |

Am Zuglimit waren ursprünglich 47 Kämpfe offen, mit neuer Bot-Auswahl zwei und
mit allen Änderungen null. Die Kämpfe dauern jetzt im Mittel 7,22 / 7,36 / 7,38
Züge bei einem / zwei / drei Perks. Ein Kontrolllauf mit Seed 2026 ergab
45,88–53,24 % für die Figuren und ebenfalls null offene Kämpfe.

## Grenzen und Spieltest

Die Simulation zieht gleichverteilt aus dem Pool. Sie bildet weder Shop-Auswahl
noch Turnierfortschritt oder menschliche Strategien ab. Eine Perk-Quote zählt
jeden Kampf mit dem ausgerüsteten Perk, auch wenn er nie eingesetzt wurde.
Die Testgrenzen von 43–57 % für Figuren und 37–63 % für Perks dienen als
Warnschwellen für diese Simulation.

Energydrinks bleiben ohne teuren Angriff wenig nützlich. Die niedrigeren
Schadenswerte verringern den Nutzen eines ganzen Zuges für Energie.
Im Spieltest gezielt Energydrinks mit und ohne Deadline Panic vergleichen,
Copy & Paste gegen langsame Angriffe testen und mehrfache Power Naps
mit Hacker ausprobieren. Der Schadensbonus von Power Nap multipliziert sich weiterhin.
