# Ngobrol: indonesiano per tutti i giorni (app Android)

App nativa per Android (Kotlin + Jetpack Compose), pensata per il Google Pixel 10 Pro Fold.

## Cosa c'è dentro

- **Lezioni** in stile Babbel: 16 lezioni in 6 situazioni reali (saluti, spesa, ristorante, spostamenti, numeri e prezzi, salute). Ogni lezione presenta le frasi nuove e poi le esercita con ascolto, lettura, costruzione della frase, scrittura, dettato, ripetizione al microfono e un dialogo da completare. Gli errori tornano alla fine della lezione.
- **Serie** in stile Duolingo: giorni consecutivi, punti e la settimana in corso.
- **Promemoria giornaliero**: una notifica all'ora che scegli, solo nei giorni in cui non hai ancora fatto una lezione.
- **Frasario**, **Pratica** (quiz) e **Basi** (pronuncia e grammatica).
- Interfaccia in **inglese o italiano** (selettore EN/IT in alto).
- **Layout adattivo**: un pannello sullo schermo esterno, due pannelli affiancati su quello interno.
- Audio con la voce indonesiana del telefono; riconoscimento vocale di Google per la ripetizione.

## Installarla sul tuo Pixel

1. **Installa Android Studio** sul Mac (gratis): https://developer.android.com/studio
2. **Apri il progetto**: in Android Studio scegli *Open* e seleziona questa cartella `Ngobrol`. Al primo avvio scarica Gradle e le librerie, quindi ci vuole qualche minuto. Se propone di aggiornare il plugin Android Gradle, puoi accettare.
3. **Prepara il telefono**: *Impostazioni › Informazioni sul telefono*, tocca 7 volte *Numero build* per attivare le Opzioni sviluppatore. Poi in *Impostazioni › Sistema › Opzioni sviluppatore* attiva *Debug USB*.
4. **Collega il Pixel** al Mac con il cavo USB e accetta la richiesta di autorizzazione sul telefono.
5. In alto in Android Studio scegli il tuo Pixel e premi **Run** (il triangolo verde). L'app si installa e si apre.

Dal secondo avvio in poi la trovi tra le app del telefono, anche senza il Mac.

### Prima di iniziare

- **Voce indonesiana**: se le frasi non si sentono, vai su *Impostazioni › Accessibilità › Output sintesi vocale*, motore Google, e installa la lingua *Indonesiano*.
- **Notifiche**: al primo avvio l'app chiede il permesso di inviarle; accettalo per ricevere il promemoria.
- I progressi sono salvati sul telefono.

## Struttura

- `Content.kt`: tutte le frasi, i dialoghi e le parole (indonesiano, inglese, italiano)
- `Lesson.kt`: le lezioni e gli esercizi
- `Ui.kt`: le schermate
- `Core.kt`: progressi, voce, promemoria
