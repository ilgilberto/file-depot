# Deploy remoto con `mvn clean deploy`

La fase Maven `deploy` è configurata per:

1. eseguire test e packaging;
2. copiare il JAR sul server tramite `scp` in un file temporaneo;
3. rimuovere soltanto i vecchi `app/*.jar`;
4. installare il nuovo JAR come `app/file-depot.jar`;
5. eseguire `docker compose up -d --build --force-recreate file-depot`;
6. mostrare lo stato del servizio.

## Prerequisiti locali

Devono essere disponibili nel `PATH` i client OpenSSH `ssh` e `scp`.

Su PowerShell:

```powershell
ssh -V
```

Il deploy usa autenticazione a chiave e modalità non interattiva. La password SSH non deve essere scritta nel POM.

## Configurazione SSH consigliata

Creare o aggiornare:

```text
C:\Users\<utente>\.ssh\config
```

Esempio:

```sshconfig
Host file-depot-prod
    HostName <IP_O_HOST_DEL_SERVER>
    User root
    IdentityFile C:/Users/<utente>/.ssh/id_ed25519
```

Verificare prima il collegamento e accettare manualmente la host key:

```powershell
ssh file-depot-prod
```

La chiave pubblica deve essere presente sul server in `~/.ssh/authorized_keys`.

## Percorso remoto

Il POM usa come valore predefinito:

```text
/root/traefik-docker/apps/file-depot
```

In tale directory devono già essere presenti `compose.yaml`, `Dockerfile`, `.env` e la cartella `app`.

## Deploy

```powershell
mvn clean deploy
```

## Override senza modificare il POM

```powershell
mvn clean deploy `
  -Ddeploy.ssh.target=root@<IP_SERVER> `
  -Ddeploy.remote.dir=/root/traefik-docker/apps/file-depot
```

## Build locale senza pubblicazione remota

```powershell
mvn clean deploy -Dremote.deploy.skip=true
```

In alternativa, per il solo artefatto locale:

```powershell
mvn clean package
```

## Note operative

- Il comando elimina esclusivamente i JAR presenti in `<remoteDir>/app`; non tocca `app/db` né `app/files`.
- Il container precedente continua a funzionare durante il trasferimento e la build della nuova immagine; viene ricreato solo nella fase finale.
- Se l'utente SSH non può eseguire Docker, va aggiunto al gruppo `docker` oppure il comando remoto va adattato a `sudo docker compose` con una configurazione `sudoers` non interattiva.
- Non usare FTP non cifrato: SCP/SFTP protegge credenziali e contenuto durante il trasferimento.
