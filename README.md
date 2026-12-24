<div align="center">

<img src="assets/logo.png" alt="SkyHand" width="140">

# SHWESelection

*Montre à chaque joueur le contour de la zone qu'il choisit avec WorldEdit, avec des display envoyés à lui seul.*

<img src="https://img.shields.io/badge/Paper-26.4-f2a900?style=for-the-badge" alt="Paper 26.4"> <img src="https://img.shields.io/badge/Java-25-e76f00?style=for-the-badge" alt="Java 25"> <img src="https://img.shields.io/badge/SkyHand-Opale%20%C2%B7%20Build-3aa655?style=for-the-badge" alt="SkyHand Opale · Build">

</div>

---

## Présentation

Le contour de la zone qu'un joueur choisit avec WorldEdit (ou FastAsyncWorldEdit) : une barre le long de chaque arête, un bloc
de couleur sur ses deux points, et, s'il le demande, le contour de la copie qu'il s'apprête à coller, là où elle se collerait.

- **Rien n'existe dans le monde.** Chaque barre est un display de bloc fabriqué par le serveur et envoyé au seul joueur
  concerné : pas d'entité à sauvegarder, pas de suivi, pas de particules renvoyées à chaque instant. Un cuboïde ordinaire tient en
  douze barres, une zone immense en `affichage.barres-maximum` au plus.
- **Rien n'est renvoyé tant que la zone ne change pas.** Le jeu du joueur garde les barres ; elles sont remplacées en un
  seul lot quand il choisit un autre point, étend, contracte ou efface sa zone.
- **Formes.** Cuboïde, polygone et polyèdre par leurs arêtes ; cylindre par ses deux cercles et quatre arêtes ; sphère et
  ellipsoïde par leurs trois grands cercles. Une arête de plus de 64 blocs est coupée en morceaux pour rester visible de partout.
- **Baguette.** Selon `selection.baguette-obligatoire`, le contour n'est montré que tant que le joueur tient la baguette
  de WorldEdit en main, ou en permanence.
- **Le choix de chaque joueur** (`/zone` pour sa sélection, `/zone copie` pour sa copie) est gardé d'une connexion à l'autre.
- **La sélection n'est que lue.** Un joueur qui change de monde retrouve sa zone en revenant.

Les barres et les points se règlent dans `config.yml` : blocs, épaisseur, éclairage, vue à travers les blocs, portée.

Utilisé sur : **Opale · Build**.

## Dépendances

- Requise, une des deux : `FastAsyncWorldEdit` ou `WorldEdit`
- Optionnelle : `PlaceholderAPI` (`%shweselection_zone%` et `%shweselection_presse_papiers%` valent `yes` ou `no` selon le choix
  du joueur, pour un bouton de menu)

## Commandes

| Commande | Alias | Description | Permission |
|---|---|---|---|
| `/zone` | — | Montre ou cache le contour de sa zone (gardé d'une connexion à l'autre). | `shweselection.zone` |
| `/zone copie` | — | Montre ou cache le contour de la copie qu'on s'apprête à coller. | `shweselection.zone` |
| `/shweselection reload` | — | Recharge `config.yml` et `messages.yml` et redessine les contours. Un fichier invalide ne change rien, le message dit le fichier et la ligne ou la clé en cause. | `shweselection.admin.reload` |
| `/shweselection info` | — | Joueurs qui voient un contour et nombre d'affichages. | `shweselection.admin.info` |

## Permissions

| Permission | Description | Par défaut |
|---|---|---|
| `shweselection.zone` | Voit le contour de sa zone WorldEdit et le montre ou le cache avec `/zone`. | `op` |
| `shweselection.admin` | Toute l'administration (parent des deux suivantes). | `op` |
| `shweselection.admin.reload` | Recharger `config.yml` et `messages.yml`. | `op` |
| `shweselection.admin.info` | Voir les contours montrés en ce moment. | `op` |

## Configuration

Fichiers par défaut, avec des valeurs d'exemple. Cliquez sur un fichier pour l'ouvrir :

<pre>
plugins/SHWESelection/
├── <a href="src/main/resources/config.yml">config.yml</a>
├── <a href="src/main/resources/messages.yml">messages.yml</a>
└── joueurs.yml   le choix des joueurs, écrit par le plugin
</pre>

Les fichiers sont créés au premier démarrage. Une clé absente d'un fichier plus ancien que le jar prend la valeur du jar.

## Compilation

Java 25 et Maven :

```bash
mvn clean package
```

Le pom parent et les classes communes viennent de [SHSocle](https://github.com/CryLegende/SHSocle) : `mvn install` dans son dossier avant la première compilation.

Le jar est généré dans `target/`.

---

<div align="center">

<sub>Développé par <b>Cry_Legende</b> pour le serveur <b>SkyHand</b> · Tous droits réservés</sub>

</div>
