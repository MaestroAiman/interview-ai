#!/bin/bash
# Génère un FAUX compte de service Firebase (clé RSA jetable, aucun droit sur aucun projet).
# Le legacy exige ce fichier au démarrage ; avec l'émulateur Firestore il n'est jamais validé,
# et s'il l'était par erreur, l'authentification échouerait : la vraie base ne peut pas être touchée.
set -e
cd "$(dirname "$0")"
mkdir -p secrets
openssl genrsa -out secrets/fake-key.pem 2048 2>/dev/null
# Clé sur une seule ligne, retours à la ligne échappés pour le JSON (\n littéral).
KEY=""
while IFS= read -r line; do KEY="$KEY${line%$'\r'}\\n"; done < secrets/fake-key.pem
cat > secrets/firebase-service-account.json <<JSON
{
  "type": "service_account",
  "project_id": "interview-simulator-pfa",
  "private_key_id": "0000000000000000000000000000000000000000",
  "private_key": "$KEY",
  "client_email": "fake@interview-simulator-pfa.iam.gserviceaccount.com",
  "client_id": "000000000000000000000",
  "token_uri": "https://oauth2.googleapis.com/token"
}
JSON
rm secrets/fake-key.pem
echo "secrets/firebase-service-account.json généré (faux)."
