# FPV Drone (Fabric, Minecraft Java 26.3), Version 0.8.11

Stand: erster Entwurf. Die Flugphysik ist separat getestet, die Mod selbst wurde
noch NICHT gegen Minecraft kompiliert oder im Spiel gestartet.

## Bauen
Variante A, ohne Installation (GitHub):
1. Neues Repository anlegen und den Inhalt dieses Ordners hochladen
   (auch den versteckten Ordner .github).
2. Reiter "Actions" > "build" abwarten.
3. Unten beim Lauf "fpvdrone-mod" herunterladen und entpacken.

Variante B, lokal: JDK 25 und Gradle 9.7.1 installieren, dann in diesem Ordner
`gradle build`. Die Datei liegt in build/libs/.

## Installieren
1. Fabric Loader für 26.3 installieren (fabricmc.net).
2. Fabric API für 26.3 und die fpvdrone-JAR in den Ordner "mods" legen.

## Funke
1. In EdgeTX ein eigenes Modell für den Simulator anlegen (HF-Module aus).
2. Per USB (Datenkabel, oberer USB-C-Port) anschließen, "USB Joystick (HID)" wählen.
3. In der Welt K drücken und den 7 Schritten folgen (jeweils mit K bestätigen).

## Tasten (in den Optionen änderbar)
V  FPV starten/beenden      K  kalibrieren
N  Drohne wechseln          M  Acro/Angle (ohne Schalter)
J  Drohne zurücksetzen      B  Motorsound an/aus
H  Renntor setzen           U  letztes Tor entfernen
O  Einstellungsmenü (rechter Stick; N wechselt auch im Menü die Drohne)

Nach dem Start muss Throttle einmal ganz unten sein.

## Grenzen
- Nur Client. Die Spielfigur bleibt stehen (und ist angreifbar).
- Reichweite = geladene Chunks um die Spielfigur.
- Drohnen lassen sich hinstellen; V startet dann dort (Umkreis 6 Blöcke).
  Die hingestellte Drohne bleibt stehen, die fliegende ist unsichtbar.
- Fernbedienung und Goggles (aufsetzbar) sind Deko.
- Drohnen: Kreativinventar "Werkzeuge" oder /give @s fpvdrone:racer (nur Einzelspieler).
- Blickfeld über die Minecraft-Option "Sichtfeld" einstellen (z. B. 110).
- Flugwerte stehen in DroneType.java.

## Verbinden (ab 0.9.0)
1. Drohne hinstellen (Block).
2. Auf die Drohne zielen, Rechtsklick mit der **Fernbedienung** = verbunden.
3. Auf dieselbe Drohne zielen, Rechtsklick mit den **Goggles** = verbunden.
4. Goggles in der Hand, nicht auf die Drohne zielen, **Rechtsklick** = Flugmodus an/aus (max. 10 Blöcke Abstand). V funktioniert ebenfalls, aber nur wenn verbunden.

## 0.9.1
- Rechtsklick mit den Goggles (nicht auf die Drohne zielen) setzt sie auf UND startet den Flug.
- Beenden mit V. Die Drohne steht dann als Block dort, wo sie gelandet ist, und bleibt verbunden.

## 0.9.2
- Beim Flugstart verschwindet der Drohnen-Block, beim Landen steht er wieder da.
- Beim Beenden wird die Brille automatisch abgesetzt (zurück ins Inventar).
- Fernbedienung bleibt beim Fliegen sichtbar in der Hand, Modell gedreht.

## 0.9.3
- Flugstart (Rechtsklick Goggles oder V): Brille wird aufgesetzt und die Fernbedienung aus dem Inventar in die Hand genommen.

## 0.9.57 – Chunk-Lader (neu, anderer Ansatz)
- Beim Flug fliegt der echte Spieler (unsichtbar) mit der Drohne mit. Der Server lädt und sendet die Chunks um die Drohne.
- Am Startort bleibt eine Pilot-Kopie mit Goggles und Fernbedienung stehen.
- Beim Beenden (V) kommst du zum Startort zurück; die Mod wartet, bis der Boden dort geladen ist.
- Taste C schaltet den Chunk-Lader an/aus (gilt ab dem nächsten Flug). Ohne ihn gilt das alte Verhalten.
- Unbedingt zuerst in einer Kopie der Welt testen.

## 0.9.58 – Chunk-Lader: Diagnose
- Der Server-Spieler wird jetzt jeden Tick direkt zur Drohne gesetzt (nicht nur über Client-Pakete).
- Die Mod schreibt `[fpvdrone] ...`-Zeilen ins `latest.log` (Flugstart, alle 2 s Position und ob der Chunk geladen ist).

## 0.9.59 – Mehr Diagnose
- Jeder Rechtsklick mit Goggles/Fernbedienung, jeder Startversuch und jede Bildschirm-Meldung steht jetzt als `[fpvdrone]`-Zeile im `latest.log`.

## 0.9.60 – Startplatz
- Neuer Block **Startplatz** (Kreativ-Reiter „Werkzeuge“): flache dunkle Platte mit gelbem Rand und weißem H, leuchtet leicht (Licht 5).
- Stelle ihn hin und setze die Drohne darauf. Er bricht ab, wenn der Boden darunter fehlt.

## 0.9.61
- Das **H des Startplatzes** ist im Flug als gelbe Punkt-Markierung durch alles hindurch zu sehen (wie die Tore), mit einer kurzen Linie nach oben.
- Unter einer Decke sah es aus, als wäre man im Block: Die Spielerfigur (Chunk-Lader) hing 0,6 Blöcke über der Drohne. Jetzt sind ihre Augen genau an der Drohne.
- Wer auf einem Kissen/Sitz sitzt, bleibt sitzen: Die Pilot-Kopie sitzt weiter, nach dem Flug setzt sich der Spieler wieder hin.

## 0.9.62
- Pilot-Kopie am Startort war unsichtbar (Log: "Duplicate entity UUID"): Sie bekommt jetzt eine eigene Kennung, der Skin bleibt deiner.
- Log zeigt `Startplaetze bekannt: n`.

## 0.9.63
- Skin der Pilot-Kopie wird direkt vom echten Spieler übernommen (Log: `Skin: Info=... Feld gesetzt=...`).
- Log zeigt, worauf der Pilot sitzt (`Pilot: Fahrzeug=...`) und die Pose der Kopie wird übernommen.
