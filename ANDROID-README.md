# Signal Scout Android 15

Application Android WebView affichant l'interface publiée sur https://grumpy-signal-pulse-scan.base44.app, avec un panneau natif de mesures Wi-Fi et BLE.

## Compilation
Dans GitHub > Actions > Construire Signal Scout APK, lancer workflow_dispatch ou pousser sur main. Télécharger l'artefact SignalScout-Android15-APK.

## Limitations
- La vue Base44 conserve les couleurs et la présentation du site publié ; son code source React n'est pas intégré à cet APK.
- Les mesures natives apparaissent dans le panneau Radio, sans synchronisation automatique Base44.
- Les scans Wi-Fi sont soumis aux limitations et caches Android, et nécessitent la localisation activée.
- Les résultats BLE sont collectés pendant que l'activité est active.
- APK debug de test, non signé pour publication Play Store.
- Le comportement radio doit être validé sur Samsung Galaxy Android 15.
