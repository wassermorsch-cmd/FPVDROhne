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

## 0.9.64
- Zurück auf den Stand von 0.9.51 (ohne Chunk-Lader, ohne Startplatz, ohne Hauptmenü-Panorama).

## 0.9.65
- Neuer Hauptmenü-Hintergrund: Sonnenuntergang über einem See, Schatten und Lichtstrahlen, Wolken, fliegende FPV-Drohnen mit Lichtspuren und ein Spieler mit Goggles und Funke (Panorama in `assets/minecraft/textures/gui/title/background/`). Die Buttons bleiben wie bei Minecraft.

## 0.9.66
- Der Startplatz-Block ist wieder registriert (Minecraft liess Welten nicht laden, die mit 0.9.60 bis 0.9.62 gespeichert wurden, weil dieser Block fehlte). Er ist ein flacher Block mit H, leuchtet leicht.

## 0.9.67
- Drohnen-Modelle detailreicher (prozedural erzeugt): runde Motorglocken mit Kappe und Nabe, verwundene Propellerblätter, Querstreben auf den Armen, zusätzliche VTX-Platine mit Lötpads, USB-C und Kondensatoren, Linsenfassung aus Ringen, Antennengelenke, Akku mit Schnalle und Balancer-Stecker, längere Ducts bei Whoop und Cinewhoop.

- 0.9.68: Drohnen glatt statt pixelig (runde Ringe/Motoren/Schutzringe, glatte Farben, diagonale Arme).

- 0.9.69: Drohnen einfarbiger (Rahmen dunkel/weiss + eine Akzentfarbe).

- 0.9.70: Tiny Whoop nach Foto (hellblaue Schutzringe, weisse Props, weisse Kamerahalterung).

- 0.9.71: Tiny Whoop detailreicher (Platine, Schrauben, Motoren, Kabel, Akku, Kamera).

- 0.9.72: Cinewhoop nach Foto (schwarze Ducts mit Cyan-LED-Streifen, Action-Kamera, Antenne mit Zylinder).

- 0.9.73: Cinewhoop-Schutzringe kleiner.

- 0.9.74: Cinewhoop-Rand (Ring-Wand) niedriger und duenner, Ringgroesse wie 0.9.72.

- 0.9.75: Freestyle nach Foto (orange Seitenplatten, Action-Kamera, zwei Antennen, graue Props).

- 0.9.76: Freestyle-Mitte duenner.

- 0.9.77: Freestyle detailreicher.
