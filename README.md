# Fiske-GPS
En knapp som leser GPS-en på telefonen og åpner Logg fangst med posisjonen. Lagrer ingen data.

## Fiskeappen (`app/`)
Privat app for gjengen. Siden i `app/` inneholder ingen data: etter Google-innlogging hentes appen og dataene fra
Firestore, og reglene i `firestore.rules` slipper bare inn kontoer som står på medlemslista i databasen.
`dybde.json` og `relieff.jpg` er åpne kartdata (dybdekurver og havbunnsrelieff).
