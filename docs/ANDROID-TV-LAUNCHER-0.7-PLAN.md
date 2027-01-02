# Android TV Launcher 0.7 — verbindlicher Entwicklungs- und Abnahmeplan

Stand: 2027-01-02  
Zielgerät: Sony XR-65X94J, Android TV 12  
Entwicklungszweig: `beta-0.7-development`  
Ausgangsbasis: `beta-0.6-development`  
Unverändert zu erhalten: Beta 0.5

## 1. Ziel und Versionsregel

Version 0.7 bündelt die vollständige, vom Nutzer bestätigte Überarbeitung. Die bisherige Beta 0.6 ist Entwicklungsbasis, aber nicht das Auslieferungsziel. Die Versionsmetadaten werden erst im abschließenden Release-Schritt auf 0.7 gesetzt. Bis zur Abnahme wird keine finale APK erstellt oder ausgeliefert.

Eine Funktion gilt nur dann als fertig, wenn ihr vollständiger Nutzerpfad implementiert, der Code geprüft, der Build erfolgreich und die Funktion soweit möglich auf dem Sony XR-65X94J getestet wurde. Code vorhanden, CI grün und auf dem Fernseher bestätigt sind getrennte Status.

## 2. Verbindlicher Arbeitsablauf

1. Von oben nach unten arbeiten; keine stillen Prioritätswechsel und keine zusätzlichen Baustellen nebenbei.
2. Vor jedem Punkt den aktuellen Code, Beta-0.5-Verhalten, bisherige Beta-0.6-Änderungen, frühere Fehlversuche, Messwerte und dokumentierte Nutzerentscheidungen prüfen.
3. Vor einer Umsetzung relevante Open-Source-Projekte und ihre konkrete Implementierung vergleichen.
4. Nur kompatible Ansätze übernehmen. Keine fremden Assets oder Code ohne Prüfung der jeweiligen Lizenz und Herkunft kopieren.
5. Kleine, nachvollziehbare Änderungen pro Arbeitspaket; bestehende Funktionen nicht unnötig neu schreiben.
6. Nach jedem Arbeitspaket Code-Review, Build-/Testprüfung und Statusdokumentation.
7. Keine finale APK vor Abschluss sämtlicher Listenpunkte und Gesamtprüfung.
8. Keine Zusammenführung in `main`, keine Veröffentlichung und keine Änderung an Beta 0.5 ohne ausdrückliche Freigabe.

Statuswerte:
- **OFFEN** — noch nicht untersucht oder umgesetzt.
- **CODE** — implementiert, aber nicht vollständig verifiziert.
- **CI** — Build und automatisierte Prüfungen erfolgreich.
- **TV** — am Sony XR-65X94J praktisch bestätigt.
- **BLOCKIERT** — technische, rechtliche oder gerätespezifische Einschränkung dokumentiert.

## 3. Vergleichsprojekte und übertragbare Ansätze

Die folgenden Projekte wurden als technische Referenzen geprüft. Sie sind Vorbilder für konkrete Muster, keine Anweisung, ihre Projekte vollständig zu kopieren.

### 3.1 Plume Launcher
Quelle: https://github.com/aradhyas8/Plume_Launcher  
Lizenz des Projekts und einzelne Medienassets vor einer Übernahme jeweils separat prüfen.

Dokumentierte Ansätze:
- Glass-Oberflächen in Clear/Frosted/Solid; Fokus-Kachel hebt sich mit Lichtkante ab.
- Über 250 Live-Wallpaper-/Aerial-Szenen: Apple Aerial (139), Amazon Fire TV (112), NASA (4).
- Szenen werden erst bei Auswahl geladen und lokal wiederverwendet.
- Eigene MP4-Videos, Handy-Upload per QR-Code, lokale Ordner/USB.
- Aerial-Szenen können auch vom Screensaver genutzt werden.
- Stummes Video; Wiedergabe stoppt beim Verlassen des Home-Bildschirms.
- Eigene 4K-Bilder bzw. Show-Artwork mit Mindestauflösung nach Crop.

Für 0.7 übernehmen wir die Architekturideen: kuratierte Quellen, Metadaten, Auswahlvorschau, Download-on-demand, Cache-Wiederverwendung, lokale Medien, QR-/Dateiimport, Screensaver-Wiederverwendung und konsequente Wiedergabesteuerung. Keine Apple-/Amazon-Medien ungeprüft bündeln.

### 3.2 Aerial Launcher
Quelle: https://github.com/Gulianrdgd/aerial-tv-launcher  
Projekt nennt GPL-3.0; Lizenzfolgen beachten, falls Code übernommen werden soll.

Dokumentierte Ansätze:
- 289 Aerial-Videos aus Stadt, Natur, Unterwasser und Weltraum; 1080p und 4K HDR, sofern Quelle und Gerät es unterstützen.
- Dock plus App-Raster, benutzerdefinierte App-Artworks, Verschieben/Anheften/Umbenennen/Verbergen.
- Continue Watching und zusätzliche Medienzeilen.
- Screensaver nutzt Aerial-Videos.
- Eigene Fotos/Videos von USB, SD, Immich oder URL.
- Jetpack Compose for TV und Media3 ExoPlayer.

Übertragbare Ideen: breite Ambient-Kategorien, Medienbibliothek als gemeinsame Quelle für Wallpaper und Screensaver, echte Video-Engine und klare D-pad-Interaktionen. Media3/Compose nicht blind einführen; zunächst Android-TV-12-Kompatibilität, Projektarchitektur und Abhängigkeiten prüfen.

### 3.3 Vibe Launcher
Quelle: https://github.com/maydings/vibe-launcher  
README nennt MIT-Lizenz; Drittkomponenten und Assets separat prüfen.

Dokumentierte Ansätze:
- Continue-Watching-Backdrops aus mehreren Quellen und app-spezifische Provider.
- Priorisierbare Artwork-Quellen; Plex-/YouTube-Sonderfälle.
- Eigene App-Icons und Namen.
- Backup und Restore der gesamten Konfiguration.
- Remote-first Bedienung und TV-Einrichtung.
- Sony-Bravia-Geräte werden als Zielplattform erwähnt; konkrete Modell-/Android-Version weiterhin einzeln verifizieren.

Übertragbare Ideen: klare Provider-Pipeline, nachvollziehbare Quellenpriorität, eigene App-Artworks und Backup/Restore. Keine unnötigen Debloat-, DNS- oder ADB-Funktionen übernehmen, die nicht Teil unseres vereinbarten Produkts sind.

### 3.4 Glass Launcher
Quelle: https://github.com/tlfares/GlassLauncher  
README nennt MIT-Lizenz; verwendete Fonts/Assets besitzen eigene Lizenzhinweise.

Dokumentierte Ansätze:
- tvOS-artige Fokusanimation mit Zoom, Schatten, Neigung und Glanz.
- Banner zuerst, danach Icon-Fallback.
- Long-press-OK für Verschieben/Verbergen/App-Info.
- Control Center mit D-pad-orientierten Modulen.
- Glass-Blur wird einmalig aus einem verkleinerten Hintergrund berechnet; Panels verwenden den passenden Ausschnitt plus Tönung, Highlight, Innenlicht und Rand.
- Android 7.1+ Ansatz vermeidet teuren Echtzeit-Blur auf schwächeren TV-GPUs.

Übertragbare Ideen: statisches, vorberechnetes Blur statt teurem Per-Frame-Blur; getrennte Artwork-/Glass-Flächen; TV-Banner-Fallback; zurückhaltende Fokusanimation; echte Remote-Interaktion. API- und Performance-Verhalten auf Android 12 testen.

### 3.5 TV Launcher (OddOmens)
Quelle: https://github.com/OddOmens/TVLauncher  
README nennt MIT-Lizenz; einzelne Abhängigkeiten separat prüfen.

Dokumentierte Ansätze:
- acht Themes mit Live-Vorschau.
- Glass-Dock und Kacheln übernehmen Theme-Farben.
- Eigene Fotos oder stummes, gelooptes Video.
- Idle-Modus und klare Back-/Home-Fernbedienungslogik.
- Video-Backdrop als eigener Baustein.

Übertragbare Ideen: konsistente Themes, Live-Vorschau, einheitliche Farbvererbung, robuste Back-/Home-Logik und isolierte Video-Backdrop-Komponente.

### Vergleichsentscheidung
- **Wallpaper-/Screensaver-Architektur:** Plume + Aerial als primäre Referenzen.
- **Provider-/Continue-Watching-Pipeline:** Vibe als Referenz.
- **Glass-/Fokus-/Control-Center-Rendering:** Glass Launcher als Referenz.
- **Theme-/Video-/Remote-Verhalten:** TV Launcher als ergänzende Referenz.
- Übernahme bedeutet funktionsgleiche, kompatible Eigenimplementierung, nicht ungeprüftes Kopieren.
- Alle externen Assets benötigen dokumentierte Quelle, Nutzungsrecht, Attribution und stabile Download-/Cache-Strategie.

## 4. Abarbeitungsreihenfolge und vollständige Anforderungen

### Arbeitspaket 1 — Startbildschirm und App-Raster
- [ ] App-Kacheln und Icons auf die zuvor vereinbarte kompakte Größe bringen; exakte Maße aus Historie/Code rekonstruieren, nicht erfinden.
- [ ] Überdimensionierte Kacheln und zu starke Rahmen korrigieren.
- [ ] Durchgehendes Apple-TV-inspiriertes Layout erhalten.
- [ ] Vier-/Fünf-Spalten-Umschaltung samt Slider, Speicherung und Fernbedienung prüfen.
- [ ] Vollständige App-Liste ohne feste Zeilenbegrenzung.
- [ ] Banner bevorzugen, normales App-Icon als Fallback; eigene App-Artworks unterstützen.
- [ ] Fokusverhalten: dezentes Anheben/Skalieren, Schatten, Lichtkante und Animation; kein Clipping.
- [ ] Gradient und korrekte Bildschärfe wiederherstellen.
- [ ] D-pad-Fokusreihenfolge und OK-/Long-press-Verhalten vollständig testen (gebündelter Abschlusstest am Ende).
- [ ] **Nach Abschluss der laufenden Code-/CI-Prüfungen (sämtliche Fernbedienungs- und Bannerprüfungen am Sony erfolgen gesammelt im finalen Abschlusstest):** Long-press-Menü korrigieren. Die getrennten Einträge „Nach oben verschieben“ und „Nach unten verschieben“ entfallen; ein einzelner Menüpunkt „Verschieben“ bleibt.
- [ ] Verschiebemodus per D-pad: App frei durch das Raster navigieren, Position mit OK bestätigen, mit Zurück abbrechen.
- [ ] Beim Verschieben Apps automatisch nachrücken lassen; Reihenfolge dauerhaft speichern und nach Neustart wiederherstellen.
- [ ] Verschieben auf dem Sony XR-65X94J testen, einschließlich Rastergrenzen, Zeilenwechsel und Abbruch ohne unbeabsichtigte Änderung.

## 9. Fortschritt — Arbeitspaket 1

Status: **CODE** (CI- und TV-Prüfung ausstehend)

Ausgangsvergleich:
- Beta 0.5 nutzte fünf Spalten als Standard, vier als Alternative, 74-dp-Icons, 96-dp-Kachelhöhe und 10-dp-Abstand.
- Die aktuelle Beta-0.6-Basis hatte die Spalten auf 2–6 erweitert und Icon-/Kachelgrößen aus der Bildschirmbreite berechnet. Das führte zu deutlich größeren Elementen und wich von der bestätigten kompakten Fünfer-Anordnung ab.
- Die vorhandene App-Erkennung lädt bereits Android-TV-Banner, die Oberfläche verwendete bislang aber ausschließlich App-Icons.
- Die Nutzerentscheidung vom 2027-01-01 bestätigt fünf Apps pro Reihe und eine kompakte Apple-TV-artige Darstellung; exakte zusätzliche Pixel-/dp-Maße wurden nicht separat bestätigt.

Umsetzung auf `beta-0.7-development`:
- [x] Spaltenauswahl wieder auf 4 oder 5 begrenzt; Standard bleibt 5.
- [x] Kompakte Maße aus Beta 0.5 wiederhergestellt: 74 dp Icon-Fallback, 96 dp Kachelhöhe, 10 dp Abstand.
- [x] Vorhandene Android-TV-Banner werden jetzt bevorzugt; normale Icons bleiben der Fallback.
- [x] Fokusanimation moderat angepasst: 1,055 Skalierung, 200 ms beim Fokussieren, 160 ms beim Verlassen.
- [x] Clipping an den Grid-/Scroll-Containern für die Fokusbewegung gelockert.
- [ ] CI-/Compile-Prüfung. Der Workflow wurde für Pushes auf `beta-0.7-development` erweitert; für die bisherigen Commits wurde noch kein passender Push-Run zurückgegeben.
- [ ] Fernbedienungs- und Layoutprüfung auf dem Sony XR-65X94J (zurückgestellt bis zur vollständigen Fertigstellung aller Arbeitspakete).
- [ ] Bestätigung der tatsächlichen Bannerqualität und Skalierung auf dem Fernseher (zurückgestellt bis zur vollständigen Fertigstellung aller Arbeitspakete).

Code-Commit: `bb1c8a0bbeee1865dd64f84506b15e2ba380fbb3`.
CI-Konfiguration: Commit `6e02d9004651ef50e9d541c1853d805988980701` ergänzt `beta-0.7-development` als Push-Branch im Android-Build-Workflow.

### Arbeitspaket 2 — Glass-Effekt und visuelles System
Status: **CI** (gebündelte TV-Prüfung am Ende ausstehend)

Erste Umsetzung auf `beta-0.7-development`:
- [x] App-Kacheln verwenden jetzt dieselben gespeicherten Glass-Einstellungen wie die übrigen Glass-Flächen: CLEAR, FROSTED und CRYSTAL beeinflussen Füllung und Kanten.
- [x] Der Deckkraft-Slider aktualisiert App-Kacheln gezielt, ohne deren Hintergrund versehentlich durch den Control-Center-Stil zu ersetzen.
- [x] App-Kacheln sind für die gezielte Aktualisierung markiert; andere fokussierbare Oberflächen behalten ihren Control-Center-Hintergrund.
- [x] GitHub Actions Android-Debug-Build erfolgreich (Run #229, Commit `18b7f49423f38cde137b65d7e65e23d16b26be1f`).
- [ ] Sichtprüfung auf dem Sony XR-65X94J: Lesbarkeit, Kontrast, Kanten und Wirkung der drei Stile (gebündelter Abschlusstest).
- [ ] Prüfen, ob ein echter Hintergrund-Blur auf Android TV 12 performant und technisch sinnvoll umsetzbar ist. Die aktuelle Änderung erzeugt weiterhin einen transluzenten Glass-Look, keinen nachgewiesenen Echtzeit-Blur.

Code-Commit: `18b7f49423f38cde137b65d7e65e23d16b26be1f`.

- [ ] Glass-Effekt auf App-Kacheln, Icon-Karten und Control Center konsistent anwenden.
- [ ] Icon-Bild selbst scharf und unverfälscht lassen; Glass nur auf umgebende Fläche anwenden.
- [ ] Clear, Frosted und Crystal sichtbar unterscheiden.
- [ ] Glasstärke-Slider verändert alle vorgesehenen Flächen unmittelbar und speichert den Wert.
- [ ] Blur-Strategie anhand Glass Launcher untersuchen: vorberechneter Hintergrund statt teurer Per-Frame-Effekt, sofern passend.
- [ ] Fokuskontrast, Typografie, Abstände, Ränder und Lesbarkeit vereinheitlichen.
- [ ] Keine Abhängigkeit von Android-13+-APIs, wenn Android 12 Zielgerät ist.
- [ ] TV-Performance und D-pad-Animationen prüfen.

### Arbeitspaket 3 — Hintergrundbild, Bildimport und Framing
Status: **CODE** (CI- und gebündelte TV-Prüfung ausstehend)

Erste Umsetzung auf `beta-0.7-development`:
- [x] Wallpaper-Renderer aus dem nur 380-dp-hohen Hero-Bereich herausgelöst und als vollflächige Hintergrundebene direkt unter die Launcher-Oberfläche gelegt.
- [x] Wallpaper bleibt mit `CENTER_CROP` proportional, wird nicht verzerrt; das 16:9-TV-Panel erhält damit eine bildschirmfüllende Darstellung statt eines stark beschnittenen Panorama-Ausschnitts im schmalen Hero-Fenster.
- [x] Dezenter, bildschirmweiter Verlauf über dem Wallpaper verbessert die Lesbarkeit der darüberliegenden App- und Textbereiche.
- [x] Handyimport überträgt die ausgewählte Originaldatei direkt; kein Canvas-Zuschnitt und keine JPEG-Neukomprimierung im Browser mehr.
- [x] JPEG, PNG und WebP werden anhand des tatsächlichen Bildformats gespeichert; Server prüft Bildheader und Größenlimit vor dem Speichern.
- [x] Persönliche Fotos werden für die Anzeige mit begrenzter Bitmap-Auflösung dekodiert, damit große Handyoriginale nicht vollständig in den TV-RAM geladen werden müssen. Die Originaldatei bleibt unverändert gespeichert.
- [x] iPhone-HEIC/HEIF-Dateien werden beim Import zusätzlich akzeptiert (Android 12-Gerät unterstützt die HEIF-Decodierung); EXIF-Orientierung wird nur auf der Anzeige-Bitmap angewendet, das gespeicherte Original bleibt unverändert.
- [x] AndroidX ExifInterface für zuverlässige Ausrichtung anhand der EXIF-Metadaten ergänzt.
- [x] CI-Build für Originalimport und speicherschonendes Dekodieren erfolgreich (Run #234, Commit `0e3b0735721982e79a1d775b4682c76c6eb35736`).
- [ ] Insets, Crop, Orientierung und Bildwirkung werden wie vereinbart erst im gemeinsamen Sony-Abschlusstest geprüft.

Code-Commits:
- Vollbild-Hintergrund: `14536f90ebc2fcf7d1dbbc56cb3f9b5f4122c801`.
- Originalimport: `d441cbe67e1065c6713fd56f4a4d0acf9fbc43c4`.
- Speicherbewusstes Dekodieren: `0e3b0735721982e79a1d775b4682c76c6eb35736`.
- Build für den Originalimport läuft in GitHub Actions (Run #234); der zweite Commit ist im selben Push-Workflow enthalten, Ergebnis noch ausstehend.

- [ ] Hintergrund edge-to-edge über den vorgesehenen Bildschirmbereich.
- [ ] Seitenverhältnis erhalten; keine Verzerrung.
- [ ] View-Bounds, Insets, Crop und Dichte am realen TV prüfen (gebündelter Abschlusstest, nicht während der Entwicklung).
- [ ] 3840-px-Quellenbreite, wo verfügbar, beibehalten.
- [ ] Handyfotos ohne unnötige JPEG-Kompression, Verkleinerung oder erneute Kompression importieren.
- [ ] Importierte Originaldatei bzw. verlustarme Kopie speichern und Metadaten/Orientierung korrekt behandeln.
- [ ] Control-Center-Knopf vollständig innerhalb des vorgesehenen Bereichs halten.

### Arbeitspaket 4 — Hintergrundbibliothek und Ambient Studio
Status: **CODE** (CI- und gebündelte TV-Prüfung ausstehend)

Ziel ist eine breite, kuratierte Medienbibliothek, nicht eine NASA-only-Galerie.

Erste Umsetzung:
- [x] CC0-Katalog-Metadaten für die vorhandenen Ambient-Motive einschließlich tatsächlicher Auflösung in die Datenstruktur übernehmen.
- [x] Kategorien in der Galerie nutzerfreundlich auf Deutsch darstellen.
- [x] Quelle transparent als 24 lizenzfreie 1920×1080-Illustrationen mit stillen und animierten Varianten beschreiben; nicht als fotorealistische Premium-Aufnahmen ausgeben.
- [x] Katalog-HTTP-Fehler mit Statuscode melden und User-Agent auf Version 0.7 aktualisieren.
- [x] Fotoimport-Hinweis an den neuen Originaldatei-Transfer angepasst.
- [x] Vier neue Commons-Fotogalerien eingebunden: „Aquarium & Unterwasser“ (Category:Underwater photographs of aquaria), „Kamin & Feuer“ (Category:Fireplaces with fire), „Natur & Landschaft“ (Category:Quality images of landscapes) und „Städte & Skylines“ (Category:Cityscapes).
- [x] Pro Commons-Datei Urheber, konkrete Lizenzbezeichnung, Lizenz-URL soweit vorhanden, Original-URL und Bildabmessungen aus den Metadaten übernehmen; Dateien ohne konkrete Lizenzangabe werden nicht in die Galerie aufgenommen.
- [x] Die Kategorien wurden anhand der tatsächlichen Wikimedia-Commons-Kategorien geprüft. Referenzen: https://commons.wikimedia.org/wiki/Category:Underwater_photographs_of_aquaria, https://commons.wikimedia.org/wiki/Category:Fireplaces_with_fire, https://commons.wikimedia.org/wiki/Category:Quality_images_of_landscapes und https://commons.wikimedia.org/wiki/Category:Cityscapes.
- [x] Pexels nicht als direkte Wallpaper-Weiterverteilungsquelle verwenden: Die Pexels-Lizenz untersagt die Weiterverteilung auf anderen Stockfoto-/Wallpaper-Plattformen. Referenz: https://www.pexels.com/de-de/license/.
- [ ] CI-Build der Galerie-/Metadatenänderungen und des iPhone-HEIC-/EXIF-Imports (finaler Lauf für den neuesten Stand wird geprüft).
- [ ] Zusätzliche hochwertige Foto-/Videoquellen für Natur und Städte prüfen; Lizenz, Originalauflösung, direkte Download-URL und Codec müssen vor Integration bestätigt werden.
- [ ] Sony-Decoder-/Video- und Galerieprüfung ausschließlich im gebündelten Abschlusstest.

Sammlungen:
- [ ] Apple-Aerial-artige Landschafts- und Stadtaufnahmen.
- [ ] Amazon-Fire-TV-artige Ambient-Sammlungen, nur bei geklärten Nutzungsrechten.
- [ ] NASA: Erde, Weltraum, Planeten, Galaxien und wissenschaftliche Visualisierungen.
- [ ] Natur: Wälder, Berge, Seen, Wasserfälle, Meere und Jahreszeiten.
- [ ] Aquarium: tropisches Riff, Fische, Quallen und Tiefsee.
- [ ] Kamin: klassisch, modern und weitere Varianten.
- [ ] Städte, Architektur, Nachtaufnahmen und Skylines.
- [ ] Abstrakte und künstlerische Hintergründe.
- [ ] Eigene Bilder und Videos, lokale Ordner und USB.
- [ ] Handy-Import, optional komfortabel per QR-Code im lokalen Netzwerk.
- [ ] Weitere Ambient-Kategorien nach Qualität und Rechteklärung.

Bibliotheksarchitektur:
- [ ] Getrennte Bereiche „Statische Hintergründe“ und „Ambient Studio“.
- [ ] Kategorien, Quellen, Titel, Auflösung, Seitenverhältnis, Laufzeit, Codec, Urheber und Lizenz speichern.
- [ ] Vorschau und klarer ausgewählter Zustand.
- [ ] Erst bei Auswahl herunterladen (download on demand).
- [ ] Begrenzter Cache mit Wiederverwendung und Speicherverwaltung.
- [ ] Favoriten und zuletzt verwendet.
- [ ] Bereits geladene Medien offline verfügbar halten.
- [ ] Fehler-/Nichtverfügbar-Zustand statt stiller Rückkehr zu einem unerwarteten Standard.
- [ ] 4K-Originale bevorzugen; Vorschaubilder niemals als finale 4K-Wallpaper ausgeben.
- [ ] Quellen-/Lizenznachweis je Asset; keine ungeprüften Apple-/Amazon-/Pexels-Dateien einbetten.
- [ ] NASA und Open-Access-Quellen als eine Teilmenge behandeln, nicht als alleinige Bibliothek.

Ambient- und Screensaver-Wiedergabe:
- [ ] Tatsächliche Video-Wiedergabe am Sony nachweisen, nicht nur Video-Katalogeinträge.
- [ ] Unterstützte Container/Codecs des XR-65X94J berücksichtigen.
- [ ] Stumm, korrektes Looping, Pause beim Verlassen des Home-Bildschirms und Fortsetzen bei Rückkehr.
- [ ] Lebenszyklus, Decoder-Freigabe, Speicher und Netzwerkfehler behandeln.
- [ ] Gemeinsame Nutzung heruntergeladener Szenen durch Wallpaper und Screensaver, kein doppelter Download.
- [ ] Statischer Fallback, wenn Video nicht unterstützt wird.
- [ ] Standardhintergrund bei Erstinstallation; Nutzerwahl hat Vorrang.
- [ ] Offline-Standardressource in der APK prüfen, damit Erststart ohne Netzwerk nicht schwarz bleibt.

### Arbeitspaket 5 — Control Center
Status: **CODE** (CI und gebündelter Sony-Abschlusstest ausstehend)

Erste Umsetzung:
- [x] Schnellzugriffe WLAN und Bluetooth bleiben direkt mit Android-Systemeinstellungen verbunden.
- [x] Anzeige öffnet die Android-Anzeigeeinstellungen; Hintergrund führt in die vorhandene Wallpaper-Auswahl.
- [x] Sony-Audio-Schnellzugriff ergänzt: ruft den vom TV gemeldeten IRCC-Befehl ActionMenu/QuickSettings auf. Das öffnet Sonys Quick-Settings-Menü als Einstieg; die Auswahl „Audioausgabe/Lautsprecher“ selbst bleibt bis zum XR-65X94J-Abschlusstest ausdrücklich unbestätigt.
- [x] Beim Schließen des Control Centers wird der vorherige D-pad-Fokus wiederhergestellt.
- [x] App-Spaltensteuerung an die bestätigten vier-/fünfspaltigen Layouts angepasst; inkonsistente Werte 2–6 entfernt.
- [x] Neuaufbau des Startbildschirms nach Änderung der Spaltenzahl setzt den Control-Center-Zustand sauber zurück.
- [x] CI-Build der Control-Center-Grundbereinigung erfolgreich (Run #251, Commit `a3600d94ea7e404750221a9a146008657b42beea`) und Planaktualisierung erfolgreich (Run #252).
- [ ] CI-Build mit sichtbar eingebundener Sony-Verbindungseinrichtung und Modellabfrage (Run #253 und Folgecommits laufen).
- [ ] Position, Clipping und Animation, vollständige Fernbedienungsnavigation, Scrollverhalten, Glasflächen und Sony-Systemdialoge werden ausschließlich im gebündelten Abschlusstest geprüft.

Noch offen:
- [x] Audio-Schnellzugriff im Control Center wieder eingefügt: Sony ActionMenu/QuickSettings-Code wird dynamisch aus getRemoteControllerInfo ermittelt und per IRCC gesendet; Code wird lokal gespeichert. Das ist der Quick-Settings-Einstieg, keine Behauptung, dass der Audio-Menüpunkt bereits automatisch ausgewählt wird.
- [ ] Sleep-Timer muss in der finalen Gesamtprüfung auf echte Standby-Wirkung geprüft werden; der Countdown allein reicht nicht.

### Arbeitspaket 6 — Sony-spezifische Funktionen
Status: **CODE** (Modell-/Firmwareprüfung und Sony-Abschlusstest ausstehend)

Recherche- und Implementierungsstand:
- [x] Vorhandenen Sony-IP-Control-Prototyp und frühere Fehlversuche geprüft.
- [x] Sony-Verbindungseinrichtung in das Control Center eingebunden; IP-Adresse und Pre-Shared Key werden abgefragt.
- [x] Einrichtungstext nennt den Weg über Einstellungen → Netzwerk → Heimnetzwerk einrichten → IP-Steuerung und die Authentifizierung „Normal und Pre-Shared Key“.
- [x] Verbindung prüft jetzt zusätzlich per `getSystemInformation` Modellname und Modellkennung und fragt die Remote-Kommandoliste ab.
- [x] SleepTimer-IRCC-Code wird nur erkannt und mit PowerOff/Sleep verglichen; bei identischem Code wird er ausdrücklich nicht gesendet.
- [ ] CI-Build der sichtbaren Verbindungseinrichtung und Modellabfrage.
- [ ] Auf dem XR-65X94J prüfen, ob `getSystemInformation`, `getRemoteControllerInfo` und IRCC-IP mit PSK erreichbar sind.
- [ ] Am XR-65X94J bestätigen, dass der dynamisch erkannte ActionMenu-/QuickSettings-IRCC-Befehl das Quick-Settings-Overlay öffnet und der Punkt „Audioausgabe“/„Lautsprecher“ dort direkt erreichbar ist.
- [ ] Prüfen, ob ein direkter Export der Audioausgabe-Auswahl möglich ist; `setSoundSettings(outputTerminal)` bleibt wegen ausschließlich belegter Professional-Display-Dokumentation gesperrt.
- [ ] Falls ActionMenu/QuickSettings auf dem Gerät nicht gemeldet wird, den Schnellzugriff mit klarer Fehlermeldung deaktivieren statt eine falsche Aktion auszuführen.
- [ ] Bereits fehlgeschlagene Ansätze nicht erneut als direkte Audioausgabe-Auswahl verwenden: SpeakerDialogActivity, SoundSettingActivity, ACTION_SOUND_SETTINGS. HomeTheatreControl ist separat als Soundbar-Aufweckpanel dokumentiert, aber kein belegter Audioausgabe-Umschalter.
- [ ] Keine generische Android-Tonseite als Ersatz.
- [ ] Sleep-Timer muss den TV tatsächlich in Standby versetzen; Countdown allein genügt nicht.
- [ ] Native Timer-Auswahl oder sicherer assistierter Ablauf muss am Sony bestätigt werden.

Technische Grenze:
- Sony dokumentiert für BRAVIA Professional Displays REST-Endpunkte wie `setSoundSettings(outputTerminal)` und `setPowerStatus(false)`. Diese Pro-Display-Dokumentation ist kein Nachweis, dass der Consumer XR-65X94J dieselben Endpunkte anbietet. Sie werden deshalb nicht ungeprüft eingebaut.
- Für Consumer-BRAVIA-Android-TVs ist der lokale JSON-RPC-/IRCC-IP-Weg mit PSK über `/sony/system` und `/sony/IRCC` ein dokumentierter Community-/Integrationsansatz. Die konkrete Modellunterstützung wird per Laufzeitabfrage und finalem Gerätetest verifiziert.
- Quellen: https://pro-bravia.sony.net/remote-display-control/rest-api/reference/ ; https://pro-bravia.sony.net/remote-display-control/ircc-ip/ ; https://github.com/waynehaffenden/bravia ; https://github.com/NextDom/plugin-sonybravia.

### Arbeitspaket 7 — Continue Watching
Status: **CODE** (CI und gebündelter Sony-Abschlusstest ausstehend)

Erste Umsetzung:
- [x] Bestehende Watch Next- und Preview-Program-Abfrage unverändert erhalten; kein unbelegter Umbau der Provider-Abfrage.
- [x] Poster-Lader unterstützt nun `content://`, `file://`, `android.resource://` sowie HTTP(S)-URLs getrennt über passende Ladepfade.
- [x] HTTP(S)-Poster erhalten Timeouts, Statuscode-Prüfung und ein Größenlimit von 12 MB; auch lokale Provider-Streams werden beim Kopieren begrenzt.
- [x] Poster bleiben gesampelt dekodiert und im bestehenden begrenzten Cache abgelegt.
- [x] URI-Schema wird explizit geprüft; unbekannte Schemes werden nicht geöffnet.
- [x] Kein Fake-Service-Logo als Poster-Fallback; ohne Poster bleibt die neutrale Kartenfläche.
- [ ] CI-Build des neuen Poster-Laders (Run #257 läuft).
- [ ] Tatsächliche posterArtUri-Werte und URI-Schemata von Apps am Sony erfassen (nur im gebündelten Abschlusstest).
- [ ] Zugriffsrechte, Cache und finale ImageView-Bindung auf dem Gerät prüfen.
- [ ] Disney+, Prime Video, HBO Max und RTL+ testen, soweit sie Artwork bereitstellen.
- [ ] Providerabdeckung bleibt von den tatsächlich veröffentlichten TV-Provider-Daten abhängig.

### Arbeitspaket 8 — Weitere Medienfunktionen
- [ ] Active-Media-Session-Erkennung nur mit erforderlichem Nutzerzugriff einführen.
- [ ] Transportsteuerung nur dann anzeigen, wenn sie auf dem TV wirklich funktioniert.
- [ ] YouTube-Abo-Feed als separate, authentifizierte Integration mit ausdrücklicher Zustimmung behandeln; nicht als vorgetäuschte vorhandene Funktion.

### Fortschritt — Arbeitspaket 8
Status: **CODE** (CI-Prüfung der letzten Änderung läuft; Sony-/Providerprüfung bleibt Teil des gebündelten Abschlusstests)

- [x] Optionale aktive Mediensitzungen über Android MediaSessionManager integriert.
- [x] Zugriff nur nach ausdrücklicher Freigabe über Androids Benachrichtigungszugriff; ohne Freigabe keine Sitzungsabfrage.
- [x] Titel/Interpret anzeigen, wenn der aktive Provider Metadaten bereitstellt.
- [x] Transportaktionen anhand der vom jeweiligen Player gemeldeten PlaybackState-Actions ein-/ausblenden; nicht unterstützte Knöpfe werden nicht angeboten.
- [x] Keine Benachrichtigungstexte auslesen; der NotificationListenerService dient nur als Berechtigungs-Token für MediaSessionManager.
- [x] GitHub Actions Run #264 (Service/Manifest) erfolgreich.
- [ ] GitHub Actions Run #265 (Transportsteuerung nach Action-Capabilities) läuft.
- [ ] Reales Verhalten und Providerabdeckung am Sony XR-65X94J im gemeinsamen Abschlusstest prüfen.
- [ ] YouTube-Abo-Feed bleibt separate authentifizierte Integration und wird nicht als vorhandene Funktion vorgetäuscht.

Code-Commits: `1e053ab33b8c7f69c2d88e0b3ab97f14ee08f168`, `60635c9b22299d2ed7b08816597aa55220879e06`, `7531aa4f012e80746e56e336242e5a41798ee943`, `9fd9e46adf7c445145f4ee14d187b842f7ee2dd8`.

### Arbeitspaket 9 — Einstellungen und Funktionsbereinigung
- [ ] Jeden Schalter, Slider, Shortcut und Menüpunkt gegen reale Wirkung prüfen.
- [ ] Nicht funktionierende Steuerelemente entfernen.
- [ ] Einstellungen speichern und nach Neustart wiederherstellen.
- [ ] D-pad-Bedienbarkeit und verständliche Zustände prüfen.
- [ ] Fehlerzustände statt stiller Fallbacks anzeigen.

### Arbeitspaket 10 — Hintergrundfarben und Themes
- [ ] Bereits früher vereinbarte Farbpalette aus Gesprächs-/Projektverlauf rekonstruieren.
- [ ] Keine Farben oder Hex-Werte erfinden.
- [ ] Sichtbare Auswahl mit Live-Vorschau.
- [ ] Farbe konsistent auf Launcher-/Glass-/Control-Center-Flächen anwenden.
- [ ] Auswahl dauerhaft speichern.
- [ ] Falls die frühere Palette nicht belegbar ist, vor Implementierung Nutzerklärung einholen.

### Arbeitspaket 11 — Gesamtprüfung und 0.7-Auslieferung
- [ ] Vollständiger Vergleich mit Beta 0.5 und dem aktuellen Entwicklungszweig.
- [ ] Code-Review aller geänderten Dateien und Abhängigkeiten.
- [ ] Keine unbeabsichtigten Regressionen.
- [ ] Unit-/Instrumentierungs-/UI-Tests ergänzen, soweit praktikabel.
- [ ] CI-Build erfolgreich.
- [ ] D-pad-/Remote-Test auf dem Sony XR-65X94J.
- [ ] Wallpaper- und Video-Test einschließlich Neustart, Netzwerkverlust und App-Wechsel.
- [ ] Continue-Watching- und Sony-Audio-/Sleep-Timer-Test.
- [ ] Versionsmetadaten erst jetzt auf 0.7 setzen.
- [ ] Finale APK erstellen und Hash/Build-Commit dokumentieren.
- [ ] Erst nach Nutzerabnahme veröffentlichen bzw. mergen.

## 5. Technische Leitplanken

- Zielgerät bleibt Sony XR-65X94J mit Android TV 12.
- Bestehende Kotlin-/Android-View-Architektur zunächst erhalten. Größere Frameworkwechsel nur mit belegtem Nutzen und gesonderter Kompatibilitätsprüfung.
- Video-Engine nicht allein nach Features wählen: Codec-Support, Ressourcen, Lebenszyklus und Sony-Verhalten entscheiden.
- Netzwerkquellen benötigen Timeouts, HTTP-Statusprüfung, saubere Verbindungsfreigabe, Größenlimits und Cache-Strategie.
- Alle Medienassets benötigen Herkunft, Lizenz, Attribution und möglichst stabile Download-URL.
- Android-12-Kompatibilität hat Vorrang vor modernen APIs, die erst ab Android 13+ verfügbar sind.
- Beta 0.5 bleibt unverändert. Kein Merge nach main ohne Freigabe.

## 6. Aktueller Ausgangsbefund

Beim ersten Vergleich der aktuellen Beta-0.6-Quellen wurde festgestellt:
- `app/build.gradle.kts` trägt weiterhin `versionCode 6` und `versionName 0.6-beta`; das bleibt bis zur finalen 0.7-Auslieferung unverändert.
- `WallpaperLibrary.kt` enthält derzeit NASA, Wikimedia Commons, Museum Open Access und eine Community-CC0-Videoquelle. Das ist noch keine breit gefächerte, kuratierte Plume-/Aerial-artige Bibliothek.
- `WallpaperRenderer.kt` verwendet derzeit Android `VideoView`; Looping, stummes Playback und Lifecycle-Gates sind vorhanden, aber Sony-Codec-/Loop-/Resume-Verhalten muss auf dem Gerät bestätigt werden.
- Der aktuelle Code allein belegt nicht, dass die sichtbare Auswahl, Download-Pipeline und Wiedergabe auf dem Sony funktionieren.
- Die jüngsten Wallpaper-Änderungen der Beta-0.6-Basis sind nicht als fertig abgenommen zu betrachten.

## 7. Recherchequellen

- Plume Launcher: https://github.com/aradhyas8/Plume_Launcher
- Aerial Launcher: https://github.com/Gulianrdgd/aerial-tv-launcher
- Vibe Launcher: https://github.com/maydings/vibe-launcher
- Glass Launcher: https://github.com/tlfares/GlassLauncher
- TV Launcher: https://github.com/OddOmens/TVLauncher

Die Recherche dokumentiert die in den jeweiligen READMEs beschriebenen Funktionen. Vor einer Codeübernahme sind aktuelle Quellcodedateien, Lizenztexte, Abhängigkeiten, Commit-Stände und Android-Kompatibilität im jeweiligen Repository zu prüfen.

## 8. Arbeitsprotokoll

Jedes Arbeitspaket erhält einen Eintrag mit:
- geprüfte Dateien und relevante Ausgangs-Commits,
- verglichene Referenzprojekte und konkrete übernommene Idee,
- geänderte Dateien,
- Tests und Build-Ergebnis,
- TV-Test-Ergebnis,
- bekannte Einschränkungen,
- Status OFFEN / CODE / CI / TV / BLOCKIERT.

Keine Arbeitspakete als erledigt markieren, wenn nur die Oberfläche oder ein Codepfad existiert.
