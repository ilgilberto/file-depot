# File Depot

Applicazione web multiutente per la gestione di file e cartelle, realizzata con Java 26, Spring Boot 4.1, Spring Security, Thymeleaf e database H2 persistente.

## Funzioni incluse

- Login unico per account `root` configurato in `application.yaml` e utenti applicativi memorizzati in H2.
- Password protette con hash BCrypt strength 12.
- File e cartelle gerarchici, con creazione, upload, download, rinomina e cancellazione ricorsiva.
- Ordinamento drag-and-drop persistito nella tabella dedicata `entry_positions`.
- Isolamento dei dati: ogni utente vede solo i propri contenuti; root vede e gestisce tutti i contenuti.
- Tab amministrativa root con CRUD utenti.
- Aggiornamento coerente della proprietà dei file quando cambia lo user ID.
- Eliminazione dei file associati quando un utente viene cancellato.
- Console H2 accessibile via browser.
- UI responsive senza dipendenze JavaScript esterne.
- Utility Swing autonoma per aggiornare l'hash della password root nel file YAML.

## Requisiti

- JDK 26
- Maven 3.9+

## Avvio

```bash
mvn clean spring-boot:run
```

Aprire:

- Applicazione: `http://localhost:8080`
- Console H2: `http://localhost:8080/h2-console`

Credenziali root iniziali:

- user ID: `root`
- password: `ChangeMe!2026`

Cambiare immediatamente la password iniziale tramite l'utility Swing.

## Utility Swing per la password root

La classe `RootPasswordYamlEditor` è un'applicazione Swing con metodo `main` e non avvia Spring Boot.

Dal progetto:

```bash
mvn -Dexec.mainClass=it.gilberto.filedepot.tool.RootPasswordYamlEditor exec:java
```

Per indicare direttamente il file YAML:

```bash
mvn -Dexec.mainClass=it.gilberto.filedepot.tool.RootPasswordYamlEditor \
    -Dexec.args="src/main/resources/application.yaml" exec:java
```

L'utility chiede la password due volte, genera un hash BCrypt e sostituisce esclusivamente `app.root.password`.

## Console H2

Valori predefiniti:

- JDBC URL: `jdbc:h2:file:./data/db/file-depot;DB_CLOSE_ON_EXIT=FALSE`
- User name: `sa`
- Password: vuota

La console è lasciata anonima come richiesto ed è raggiungibile soltanto dall'host locale (`web-allow-others: false`). In un ambiente esposto in rete va disabilitata oppure ulteriormente protetta.

## Persistenza

- Database: `./data/db`
- Contenuti fisici: `./data/files/objects`

Il database contiene i metadati, non i byte dei file. Ogni contenuto fisico è salvato con una chiave UUID; il nome visualizzato e la gerarchia sono gestiti in H2. Questo impedisce path traversal e rende la rinomina indipendente dal filesystem.

## Tabelle principali

### `app_users`

- `id`
- `username`
- `password_hash`
- `last_modified_at`

### `file_entries`

- `id`
- `parent_id`
- `owner_username`
- `name`
- `kind`
- `storage_key`
- `content_type`
- `size_bytes`
- `uploaded_at`

### `entry_positions`

- `entry_id`
- `parent_id`
- `owner_username`
- `position_index`
- `updated_at`

## Configurazione principale

```yaml
app:
  root:
    username: root
    password: '$2a$12$...'
  storage:
    root: ./data/files
```

Per produzione si consiglia di sovrascrivere le proprietà tramite secret/variabili d'ambiente, configurare HTTPS, limitare la dimensione massima degli upload e disabilitare la console H2.

## Test

```bash
mvn test
```


## Inizializzazione directory H2

All’avvio `DatabaseDirectoryInitializer` crea automaticamente la directory padre configurata nel JDBC URL file-based, prima dell’inizializzazione del `DataSource`. Questo rende possibile il primo avvio anche quando `./data/db` non esiste ancora.
# file-depot
