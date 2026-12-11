# Mettre PlanIt en ligne — guide pas à pas

Ce guide installe PlanIt sur un serveur loué, avec une adresse en `https://`.
Compter environ une heure la première fois. On le suit ensemble.

Ce qu'on installe sur le serveur : **Docker** seulement. Docker fait ensuite tourner trois
« conteneurs » décrits dans `compose.yaml` :

| Conteneur | Rôle |
|---|---|
| `base` | La base de données PostgreSQL |
| `app` | PlanIt (le serveur Java) |
| `web` | Caddy : reçoit les visiteurs en HTTPS, avec un certificat gratuit et automatique |

---

## 1. Commander le serveur et le nom de domaine

Chez OVHcloud (choix du cahier des charges) :

- un **VPS** avec 2 cœurs, 4 Go de mémoire et 40 Go de disque (gamme « VPS-1 »),
  système **Ubuntu** (la version LTS la plus récente proposée), centre de données en France ;
- un **nom de domaine** en `.fr`.

Vérifier les prix sur le site au moment de commander. OVHcloud envoie ensuite par e-mail
l'**adresse IP** du serveur et l'identifiant de connexion (souvent `ubuntu`).

## 2. Faire pointer le domaine vers le serveur

Dans l'espace client OVHcloud : *Noms de domaine → ton domaine → Zone DNS*.

- Modifier (ou créer) l'enregistrement **A** du domaine (sous-domaine vide) avec l'**adresse IPv4** du serveur.
- Si le serveur a une adresse IPv6 : faire de même avec un enregistrement **AAAA**.

La prise en compte peut prendre de quelques minutes à quelques heures. Pour vérifier depuis
son ordinateur : `ping ton-domaine.fr` doit répondre avec l'adresse du serveur.

## 3. Se connecter au serveur et le sécuriser

Depuis un terminal (PowerShell sous Windows, Terminal sous macOS ou Linux) :

```bash
ssh ubuntu@ADRESSE_IP_DU_SERVEUR
```

Puis, sur le serveur :

```bash
# mettre le système à jour
sudo apt update && sudo apt upgrade -y

# pare-feu : on n'ouvre que la connexion à distance (SSH) et le web
sudo ufw allow OpenSSH
sudo ufw allow 80/tcp
sudo ufw allow 443/tcp
sudo ufw allow 443/udp
sudo ufw enable

# mises à jour de sécurité automatiques
sudo apt install -y unattended-upgrades
```

## 4. Installer Docker

```bash
curl -fsSL https://get.docker.com | sudo sh
sudo usermod -aG docker $USER
exit
```

Se reconnecter (`ssh ubuntu@ADRESSE_IP_DU_SERVEUR`), puis vérifier : `docker compose version`.

## 5. Récupérer PlanIt

```bash
git clone https://github.com/VICES-tech/Java.git planit
cd planit/planning-groupe/deploiement
```

- Si le dépôt est **privé**, GitHub demande un identifiant : utiliser son nom d'utilisateur
  et un *jeton d'accès* (GitHub → Settings → Developer settings → Personal access tokens),
  avec seulement le droit de lecture du dépôt.
- Tant que le travail n'est pas fusionné dans la branche principale, ajouter
  `-b claude/group-planning-app-yq99jv` à la commande `git clone`.

## 6. Écrire les réglages secrets

```bash
cp .env.exemple .env
openssl rand -base64 32   # → copier le résultat pour PLANIT_DB_PASSWORD
openssl rand -hex 8       # → copier le résultat pour PLANIT_CODE_INSTALLATION
nano .env                 # remplir les trois lignes, puis Ctrl+O, Entrée, Ctrl+X
chmod 600 .env            # seul toi peux le lire
```

Le fichier `.env` ne doit **jamais** être envoyé sur GitHub (il est déjà exclu par `.gitignore`).
Noter le code d'installation quelque part : il sert une seule fois, à l'étape 8.

## 7. Démarrer PlanIt

```bash
docker compose up -d --build
```

La première fois, la construction prend quelques minutes. Ensuite :

```bash
docker compose ps              # les trois conteneurs doivent être « Up » (base : « healthy »)
docker compose logs -f app     # attendre « Started PlanningGroupeApplication », puis Ctrl+C
```

Caddy obtient le certificat HTTPS tout seul au premier accès (il faut que l'étape 2 soit
prise en compte).

## 8. Créer le compte administrateur

Ouvrir `https://ton-domaine.fr` : la page propose de créer le premier compte.
Renseigner son nom, son e-mail, un mot de passe, et le **code d'installation** de l'étape 6.
Ce compte devient administrateur.

## 9. Inviter le groupe

Onglet **Membres → + Créer une invitation**, puis **Copier** et envoyer le message à chaque membre.
Chacun peut ensuite installer l'app : **Mon compte → Installer PlanIt sur ton téléphone**.
Pour le deuxième administrateur : bouton **Nommer admin** à côté de son nom.

## 10. Sauvegardes automatiques

Une sauvegarde chaque nuit à 3 h 30 (base de données + fichiers joints, gardées 14 jours) :

```bash
crontab -e
```

Ajouter cette ligne à la fin, puis enregistrer :

```
30 3 * * * $HOME/planit/planning-groupe/deploiement/sauvegarde.sh >> $HOME/sauvegarde-planit.log 2>&1
```

Tester tout de suite : `./sauvegarde.sh`, puis `ls sauvegardes`.

**Une copie hors du serveur** (si le serveur tombe en panne, ses sauvegardes partent avec lui) :
une fois par semaine, depuis ton ordinateur :

```bash
scp -r ubuntu@ADRESSE_IP_DU_SERVEUR:planit/planning-groupe/deploiement/sauvegardes ./sauvegardes-planit
```

## Mettre à jour PlanIt

Quand une nouvelle version est prête (tests verts sur GitHub) :

```bash
cd ~/planit/planning-groupe/deploiement
./sauvegarde.sh                # toujours une sauvegarde avant
git pull
docker compose up -d --build
docker compose logs -f app     # vérifier le démarrage
```

Les membres restent connectés : leurs sessions sont gardées dans la base.
Si la nouvelle version contient une migration (`V3__…`), elle s'applique toute seule au démarrage.

## Restaurer une sauvegarde

```bash
cd ~/planit/planning-groupe/deploiement
docker compose stop app
# la base : on la vide puis on recharge la sauvegarde choisie
docker compose exec -T base dropdb -U planit planit
docker compose exec -T base createdb -U planit planit
docker compose exec -T base pg_restore -U planit -d planit --no-owner < sauvegardes/base_AAAA-MM-JJ_HHMM.dump
# les fichiers joints
docker compose start app
docker compose exec -T app sh -c 'rm -rf /app/data/fichiers/*'
docker compose exec -T app tar -xzf - -C /app/data < sauvegardes/fichiers_AAAA-MM-JJ_HHMM.tar.gz
```

## En cas de problème

| Symptôme | À vérifier |
|---|---|
| La page ne s'ouvre pas | `docker compose ps` : les trois conteneurs sont-ils « Up » ? Le domaine pointe-t-il vers le serveur (`ping`) ? |
| Erreur 502 | L'application démarre encore, ou a planté : `docker compose logs app` |
| Pas de certificat HTTPS | `docker compose logs web` : en général le domaine ne pointe pas encore vers le serveur |
| `Démarrage en production impossible : variable(s) d'environnement manquante(s)` | Une ligne du fichier `.env` est vide |
| Disque plein | `df -h` ; les vidéos prennent de la place : supprimer les anciennes, ou passer à un serveur plus grand |
