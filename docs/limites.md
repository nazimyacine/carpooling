# Limites connues de PoolUp

État au 02/12/2026. Ce fichier liste ce que l'application ne fait pas encore, ou fait de façon imparfaite, pour que l'équipe puisse en parler franchement devant le jury.

## Discussion en direct (WebSocket)

- **Un abonnement déjà ouvert continue de recevoir les messages quand les droits changent.** Les droits sont vérifiés à la connexion (jeton), puis à chaque nouvel abonnement et à chaque envoi (`ChatChannelInterceptor`) : appartenance au trajet **et** compte toujours actif. Si la réservation d'un passager est annulée, ou si son compte est suspendu, pendant qu'il a la discussion ouverte, il ne peut plus envoyer de message ni se réabonner, mais il continue de **recevoir** les nouveaux messages jusqu'à sa déconnexion (fermeture de la page ou rechargement). Couper cette réception demanderait de filtrer chaque message sortant par destinataire, ce qui n'est pas fait.

## Spec OpenAPI (relevés lors de la génération du client)

Ces écarts entre la spec et le comportement réel sont compensés côté front, mais la spec pourrait être plus précise :

- **Le jeton est marqué facultatif dans les réponses de connexion et d'inscription.** Les records Java ne déclarent pas de champs obligatoires, donc le client généré type `token` comme pouvant être absent alors que le back le renvoie toujours.
- **La nullabilité de `carModel` n'est pas décrite.** Le modèle de voiture est facultatif (un passager n'en a pas), mais la spec ne dit pas qu'il peut valoir `null`.
- **Le détail des erreurs de validation n'est pas décrit.** Une réponse 400 contient une propriété `errors` (champ -> message), mais le schéma `ProblemDetail` de la spec ne la mentionne pas.

## Hors périmètre (décision d'équipe du 02/12/2026)

Tranché en équipe le 02/12/2026 (étape 3.11, SCRUM-32) : à deux jours de la défense, **on n'ajoute rien au modèle de données**. Ces points sont volontairement hors périmètre :

- **Masquer un trajet (admin)** : aucun champ ni statut prévu ; l'écran admin « Trajets » est en lecture seule.
- **Note interne sur un signalement** : pas de colonne `admin_note` dans `reports` ; un signalement est seulement ouvert ou résolu.
- **Signaler une note abusive** : `RATING` ne fait pas partie des cibles possibles d'un signalement, donc un commentaire de note ne peut pas être modéré.
- **Trajets et réservations à venir d'un compte suspendu** : rien n'est annulé automatiquement. Le compte ne peut plus se connecter, et l'admin voit ses trajets dans la liste des trajets.
- **Messages non lus** : rien dans le modèle ne permet de savoir ce qui a été lu (pas de badge de messages non lus).
- **Mot de passe oublié** : non implémenté.

Point encore ouvert, non lié à l'admin :

- **Délai pour noter** : aucune limite de temps après la fin du trajet.

## Autres limites

- **Passage des trajets à « terminé »** : une tâche planifiée le fait chaque nuit à 3 h. Entre l'heure de départ et ce passage, le trajet ne peut plus être réservé, modifié ni annulé, mais il ne peut pas encore être noté.
- **Données de démo** : leurs dates sont calculées au moment du chargement. Plusieurs jours après, les trajets « à venir » sont passés : recharger une base vide (`docker compose down -v` puis `docker compose up -d --build`, ce qui efface toutes les données locales).
- **Clé JWT** : sans `JWT_SECRET` dans `.env`, le back utilise une clé de développement connue de tous ceux qui lisent le dépôt. Elle ne doit jamais servir en dehors du poste de développement.
