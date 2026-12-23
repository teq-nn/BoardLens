# GitHub in BoardLens 0.4.1

## Öffentliche Projekte

Unter **Open ZIP → GitHub repository → Open public repository** genügt `owner/repo` oder ein GitHub-Archivlink. Dafür ist keine Anmeldung nötig.

## Private Projekte in der vorkonfigurierten APK

Die APK verwendet [BoardLens Login](https://github.com/apps/boardlens-login). Der Button **Install app** öffnet die [Installation bei GitHub](https://github.com/apps/boardlens-login/installations/new). Die Client ID ist bereits enthalten.

1. Öffne **Open ZIP → GitHub repository → Connect to GitHub**.
2. Tippe beim ersten Mal auf **Install app**. Wähle auf GitHub das Konto und unter **Only select repositories** die gewünschten Projekte. Für Organisationen kann eine Freigabe erforderlich sein.
3. Kehre zu BoardLens zurück und tippe auf **Sign in**. Ist die App bereits installiert, kannst du direkt hier beginnen.
4. Tippe auf **Copy code & open GitHub**, füge den Code ein und prüfe den App-Namen vor der Freigabe. Kehre zurück und wähle ein Projekt.
5. Später öffnest du die Liste über **My repositories**. Über **Access** erreichst du die Installation für weitere Konten. Ändere bestehende Freigaben unter GitHub → Settings → Applications → Installed GitHub Apps → Configure. Tippe anschließend in BoardLens auf **Reload**.

## Eigene GitHub App für einen separaten Build

1. Öffne [New GitHub App](https://github.com/settings/apps/new) im gewünschten Konto. Vergib einen eindeutigen Namen, z. B. BoardLens mit deinem GitHub-Namen als Zusatz. Verwende als Homepage die Projektseite oder deine GitHub-Profil-URL.
2. Aktiviere **Enable Device Flow**. Lass **Expire user authorization tokens** aktiviert. Lass Callback URL und Setup URL leer. Lass **Request user authorization (OAuth) during installation** aus und deaktiviere unter Webhook **Active**.
3. Setze **Repository permissions → Contents → Read-only**. Metadata bleibt auf Read-only. Weitere Rechte und Events sind entbehrlich.
4. Wähle **Any account** und dann **Create GitHub App**.
5. Übernimm aus den App-Einstellungen die öffentliche Client ID als `boardLensGitHubClientId` und den Namen aus dem öffentlichen Link `https://github.com/apps/NAME` als `boardLensGitHubSlug` in gradle.properties. Der Build erzeugt daraus den [Installationslink](https://docs.github.com/en/apps/sharing-github-apps/sharing-your-github-app). Verwende keine Secrets oder privaten Schlüssel.
6. Erstelle die APK mit `bash build.sh`. Die feste ID hat Vorrang. Beim Wechsel der ID muss der Nutzer sich erneut anmelden. In lokalen Builds ohne Konfiguration bleibt die manuelle Anmeldung verfügbar.

## Refresh und Offline-Daten

**Refresh** lädt für direkt importierte GitHub-Projekte das aktuelle ZIP erneut. Bei einem Repository gilt der Standardbranch, bei einem Archivlink die angegebene Referenz. Für fortlaufende Änderungen nimm einen Branch statt eines festen Commits. Es gibt keinen Upload und keinen automatischen Hintergrundabgleich. BoardLens versucht, dieselbe Datei und Ansicht wieder zu öffnen. Zoom und Auswahl werden zurückgesetzt. Bei Download- oder Importfehlern bleibt das vorige Archiv erhalten. Für Projekte aus älteren Versionen musst du die GitHub-Quelle einmal neu öffnen.

Die letzte ZIP liegt unverschlüsselt im privaten App-Speicher. **Disconnect** entfernt die lokal gespeicherten, per Android Keystore verschlüsselten Tokens. Die ZIP bleibt offline verfügbar. Lösche die App-Daten in Android, um auch das Projekt zu entfernen. Die Autorisierung kannst du in GitHub unter Settings → Applications → Authorized GitHub Apps widerrufen.

[App anlegen](https://docs.github.com/en/apps/creating-github-apps/registering-a-github-app/registering-a-github-app) · [Device Flow](https://docs.github.com/en/apps/creating-github-apps/authenticating-with-a-github-app/generating-a-user-access-token-for-a-github-app) · [Token-Erneuerung](https://docs.github.com/en/apps/creating-github-apps/authenticating-with-a-github-app/refreshing-user-access-tokens)
