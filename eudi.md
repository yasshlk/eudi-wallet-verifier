# EUDI Wallet Verifier — Brief Technique Complet pour Claude Code

> Règlement eIDAS 2.0 · Architecture ARF · Rôle Relying Party · Approche de développement  
> Badges : `eIDAS 2.0` · `OpenID4VP` · `Kotlin / Spring Boot` · `ARF Compliant` · Avril 2026

---

## 01 — La Réglementation Européenne

### eIDAS 2.0 — Le cadre légal

Le règlement **eIDAS 2.0** (EU 2024/1183, publié en avril 2024) amende eIDAS 2014 et crée un nouveau cadre pour l'identité numérique européenne. Il introduit le concept de **European Digital Identity Wallet (EUDIW)** — un portefeuille numérique que chaque État membre doit mettre à disposition de ses citoyens.

- Deadline réglementaire : **2026-2027** pour implémentation obligatoire
- Les grandes entreprises (banques, transports, télécoms, e-commerce >50M users) devront obligatoirement **accepter le wallet**

> **Architecture and Reference Framework (ARF)**  
> L'ARF est le document technique de référence qui définit tous les standards, protocoles et formats que doivent respecter les wallets, issuers et verifiers pour être conformes eIDAS 2.0. Actuellement version 1.x — mis à jour régulièrement par la Commission Européenne via GitHub.

### Les trois piliers techniques du règlement

- **Person Identification Data (PID)** — Identité de base émise par l'État (nom, date de naissance, nationalité…)
- **Electronic Attestation of Attributes (EAA)** — Attestations qualifiées ou non (permis de conduire, diplômes, IBAN, prescriptions)
- **Trust Services** — Signatures électroniques, sceaux, certificats, horodatage

### Standards et protocoles clés

| Élément | Standard | Rôle |
|---|---|---|
| `OpenID4VP` | OpenID Foundation | Protocole de présentation des preuves (Verifiable Presentations) |
| `OpenID4VCI` | OpenID Foundation | Protocole d'émission des credentials |
| `SD-JWT VC` | IETF Draft | Format de credential avec divulgation sélective |
| `ISO 18013-5` | ISO/IEC | Format mDoc pour permis de conduire mobile (mdl) |
| `DIF Presentation Exchange` | Decentralized Identity Foundation | Description des attributs requis par le verifier |
| `DCQL` | OpenID / ARF | Digital Credentials Query Language — requêtes d'attributs |
| `Trusted Lists` | ETSI TS 119 612 | Listes officielles des wallets, issuers et verifiers certifiés |

---

## 02 — Les Acteurs de l'Écosystème

L'écosystème EUDI Wallet repose sur **4 acteurs principaux** qui interagissent via des protocoles standardisés.

### Flux global
PID Provider (État) → Wallet Provider (App citizen) ↔ Issuer (EAA) ↔ Verifier / RP ← NOTRE CIBLE

text

### Acteur 1 : Wallet Provider

- **Rôle** : Fournit l'application wallet aux citoyens, sous mandat d'un État membre
- **Exemples** : France Identité (FR), Moya (CZ), apps iOS/Android nationales
- **Requis** : Certification LoA High, ARF complet, libs open-source
- **Barrière** : Haute — réservé aux États ou mandatés directs

### Acteur 2 : PID Provider

- **Rôle** : Émet l'identité de base (Person Identification Data) dans le wallet
- **Qui** : Uniquement les administrations publiques
- **Format** : PID standardisé (Règlement 2024/2977)
- **Gère** : Validité, révocation, identity proofing LoA High

### Acteur 3 : Issuer (EAA Provider)

- **Rôle** : Émet des attestations d'attributs (diplômes, permis, IBAN, prescriptions…)
- **Qui** : QTSP (Qualified) ou non-qualified TSP — banques, universités, autorités
- **Format** : SD-JWT VC ou mDoc
- **Requis** : Enregistrement dans les Trusted Lists nationales

### Acteur 4 : Verifier / Relying Party ← NOTRE RÔLE

- **Rôle** : Demande et vérifie les preuves wallet pour offrir un service
- **Qui** : Entreprises, startups, administrations
- **Protocoles** : OpenID4VP (remote) ou ISO 18013-5 (proximity)
- **Barrière** : Faible — pas de certification lourde en phase pilote

> ✅ **Pourquoi le rôle Verifier est le bon point d'entrée**  
> Aucune nécessité d'être mandaté par un État. On implémente les interfaces ARF côté consommateur, pas producteur. La complexité de certification est côté Wallet Provider et Issuer. Idéal pour un SaaS B2B ou une API d'identité vérifiée.

---

## 03 — Le Besoin Marché

### Le problème actuel (côté entreprises)

Aujourd'hui, chaque entreprise qui veut vérifier l'identité d'un client doit soit :
- Intégrer des solutions KYC tierces (Onfido, Jumio, Veriff) — coût : **2 à 15€/vérification**
- Implémenter FranceConnect (France uniquement, complexe)
- Gérer manuellement des documents papier

Problèmes actuels :
- Fragmentation : chaque pays EU a son propre système, pas d'interop transfrontalière
- Coût élevé des vérifications KYC
- Expérience utilisateur dégradée (uploads, selfies, délais 24-48h)
- Risque RGPD : stockage de données sensibles
- Absence de standard unifié

### Ce que le wallet change

Vérification **instantanée, décentralisée, privacy-by-design** : l'utilisateur présente ses attributs sans que l'entreprise stocke des copies de documents. Le verifier reçoit juste `"age_over_18": true` ou `"given_name": "Jean"`.

### Opportunités de marché

| Secteur | Use case | Attribut vérifié | Potentiel |
|---|---|---|---|
| Banque / Fintech | Onboarding KYC/AML | PID + IBAN issuer | Très grand |
| Location voiture | Vérification permis mobile | mDL (ISO 18013-5) | Grand |
| E-commerce | Preuve d'âge | age_over_18 | Grand |
| Santé | Vérification carte pro | EAA profession | Moyen |
| Immobilier | Vérification locataire | PID + adresse | Moyen |
| Travel / Aéroports | Boarding sans papier | PID + passeport | Très grand |
| **SaaS B2B** | **API Verifier white-label** | **Tous attributs** | **Notre cible initiale** |

---

## 04 — L'Existant — Ce que Propose la Commission

### Le repo officiel : eudi-srv-verifier-endpoint

La Commission Européenne fournit une **reference implementation open-source** d'un Verifier Endpoint complet :

- **Repo** : `github.com/eu-digital-identity-wallet/eudi-srv-verifier-endpoint`
- **Stack** : Kotlin + Spring Boot, Docker-ready, REST API
- **Conformité** : OpenID4VP 1.0, SD-JWT VC, mDoc, DCQL, Trusted Issuers
- **État** : Actif, releases régulières (v0.6.0+ en 2025)

### Ce que ce service fait concrètement

Il expose **deux APIs** :
- **Verifier API** : pour la Relying Party qui demande une vérification
- **Wallet API** : pour que le wallet puisse soumettre sa preuve

### Flux technique détaillé
Relying Party → POST /ui/presentations
{ requested_attributes, redirect_uri }

Verifier → Génère request_uri + QR code
Crée session interne avec nonce

Wallet User → Scanne QR / clique lien deep link
Wallet récupère request_object signé
Présente vp_token (VP)

Verifier → Valide signature, nonce, statut validité credential
Stocke résultat, retourne response_code

Relying Party → GET /ui/presentations/{id}
Reçoit attributs vérifiés → applique logique métier

text

### Stack du repo officiel

`Kotlin 1.9+` · `Spring Boot 3.x` · `Gradle` · `OpenID4VP 1.0` · `SD-JWT VC` · `ISO 18013-5 mDoc` · `DCQL` · `Docker/OCI` · `JWK/JWS signing` · `Trusted Issuers`

### Autres repos complémentaires de la Commission

| Repo | Usage |
|---|---|
| `eudi-srv-web-verifier-endpoint-23220-4-kt` | Verifier Web UI (frontend demo conforme ISO 23220-4) |
| `eudi-app-android-wallet-ui` | App wallet Android de référence |
| `eudi-app-ios-wallet-ui` | App wallet iOS de référence |
| `eudi-srv-pid-issuer` | Issuer de PID de référence pour tests |
| `eudi-doc-architecture-and-reference-framework` | L'ARF versionné sur GitHub |

---

## 05 — Notre Approche — La Solution Verifier

> 🎯 **Vision produit**  
> Construire un service Verifier EUDI Wallet clé en main, exposé comme API SaaS, permettant à n'importe quelle entreprise européenne de vérifier l'identité de ses utilisateurs via leur wallet EUDI sans complexité technique ni lourde certification.

### Notre position dans l'écosystème

Nous sommes une **Relying Party / Verifier** : nous ne gérons ni wallets, ni émission d'identité. Notre valeur est d'**abstraire toute la complexité ARF** pour que nos clients (entreprises, startups) puissent intégrer la vérification EUDI en quelques lignes d'API.

### Ce qu'on construit vs ce qu'on forke

| Couche | Source | Ce qu'on fait |
|---|---|---|
| Verifier Endpoint Core | Fork repo officiel CE | Fork `eudi-srv-verifier-endpoint`, maintenu à jour avec upstream |
| Business Logic Layer | Custom | Multi-tenant, gestion clients, règles de présentation métier |
| API Gateway / REST | Custom | API publique REST pour clients (auth, quotas, webhooks) |
| Dashboard Admin | Custom | UI pour configurer attributs requis, voir résultats, gérer tenants |
| Infra / Deploy | Custom | Docker Compose / K8s, reverse proxy, TLS, monitoring |

### Proposition de valeur différenciante

- **API simple** : un POST, un webhook — zéro connaissance d'OpenID4VP pour le client
- **Multi-tenant** : un déploiement, N clients avec leur config d'attributs
- **Privacy by design** : on ne stocke jamais les attributs — juste le résultat (OUI/NON)
- **Cross-border ready** : tous les wallets EU certifiés acceptés
- **Conforme ARF** : mise à jour continue avec les specs Commission

---

## 06 — Architecture Cible

### Vue d'ensemble des composants
┌─────────────────────────────────────────────────────────────────┐
│ NOTRE PLATEFORME │
│ │
│ ┌──────────────┐ ┌──────────────────────────────────────┐ │
│ │ API Gateway │ │ Verifier Core Service │ │
│ │ (REST/Auth) │───▶│ (fork eudi-srv-verifier-endpoint) │ │
│ │ Multi-tenant│ │ OpenID4VP · SD-JWT · mDoc · DCQL │ │
│ └──────────────┘ └──────────────────────────────────────┘ │
│ │ │ │
│ ▼ ▼ │
│ ┌──────────────┐ ┌──────────────────────────────────────┐ │
│ │ Business │ │ Session Store / DB │ │
│ │ Logic Layer │ │ (sessions, résultats vérification) │ │
│ └──────────────┘ └──────────────────────────────────────┘ │
│ │ │
│ ▼ │
│ ┌──────────────┐ ┌──────────────────────────────────────┐ │
│ │ Webhooks │ │ Admin Dashboard (UI) │ │
│ └──────────────┘ └──────────────────────────────────────┘ │
└─────────────────────────────────────────────────────────────────┘
▲ ▲
│ │
┌────────┴──────┐ ┌────────┴──────────┐
│ Client Apps │ │ EUDI Wallets │
│ (nos clients │ │ iOS · Android │
│ B2B via API) │ └────────────────────┘
└───────────────┘

text

### Exemple d'API publique (flux client)

```json
// 1. Le client crée une demande de vérification
POST /api/v1/verifications
{
  "tenant_id": "client-xyz",
  "requested_attributes": ["given_name", "family_name", "age_over_18"],
  "redirect_uri": "https://client.com/callback",
  "webhook_url": "https://client.com/webhook"
}

// 2. Notre API retourne QR / lien deep link
{
  "verification_id": "vrf_abc123",
  "qr_code_url": "https://verifier.notre-saas.eu/qr/vrf_abc123",
  "openid4vp_uri": "openid4vp://...",
  "expires_at": "2026-04-02T22:30:00Z"
}

// 3. Après présentation wallet → webhook
POST https://client.com/webhook
{
  "verification_id": "vrf_abc123",
  "status": "verified",
  "result": {
    "given_name": "Jean",
    "family_name": "Dupont",
    "age_over_18": true
  }
}
```

---

## 07 — Stack Technique

### Backend — Verifier Core (fork officiel)
`Kotlin` · `Spring Boot 3.x` · `Gradle` · `Spring Security` · `Coroutines` · `Nimbus JOSE+JWT`

### Backend — API Gateway & Business Logic
`Java 21 / Spring Boot 3` · `Spring Web MVC` · `PostgreSQL` · `Redis (sessions)` · `JWT Auth` · `Webhook dispatcher`

### Infrastructure
`Docker Compose (dev)` · `Kubernetes (prod)` · `Nginx / Traefik` · `TLS Let's Encrypt` · `GitHub Actions CI/CD` · `Prometheus + Grafana`

### Variables d'environnement clés

```properties
VERIFIER_PUBLICURL=https://verifier.notre-saas.eu
VERIFIER_JAR_SIGNING_KEY_KEYSTORE=classpath:verifier.jks
VERIFIER_JAR_SIGNING_KEY_KEYSTORE_TYPE=JKS
VERIFIER_JAR_SIGNING_KEY_ALIAS=verifier
VERIFIER_JAR_SIGNING_KEY_PASSWORD=changeit
SPRING_PROFILES_ACTIVE=prod
```

> ⚠️ **Point d'attention : Signing Keys**  
> Le Verifier doit signer ses Request Objects (JAR) avec un certificat. En phase pilote/test, un self-signed suffit. Pour la production, il faudra un certificat issu d'une CA reconnue par les Trusted Lists européennes.

---

## 08 — Roadmap de Développement

### Phase 1 — MVP (S1-S4)
- [ ] Forker et déployer localement `eudi-srv-verifier-endpoint`
- [ ] Tester le flux complet avec la Reference Implementation wallet (Android/iOS)
- [ ] Tester avec l'issuer de demo `issuer.eudiw.dev`
- [ ] Développer la surcouche API REST simple (1 tenant, attributs fixes)
- [ ] Déployer sur VPS avec Docker Compose + TLS

### Phase 2 — SaaS Core (S5-S10)
- [ ] Multi-tenant : isolation des sessions et configs par client
- [ ] Webhooks et callbacks sécurisés
- [ ] Dashboard admin minimal (config attributs, logs)
- [ ] Authentification API Keys
- [ ] Support SD-JWT + mDoc (permis de conduire)
- [ ] Tests de conformité via EUDI Conformance Test Suite

### Phase 3 — Production & Scale
- [ ] Inscription dans les Trusted Lists nationales (ANSSI France)
- [ ] Certificats de signing reconnus EU
- [ ] Support Proximity (ISO 18013-5 BLE/NFC)
- [ ] Intégration Large Scale Pilots EU
- [ ] SLA, monitoring, alerting, rate limiting

---

## Ressources clés

| Ressource | URL |
|---|---|
| Repo Verifier officiel | `github.com/eu-digital-identity-wallet/eudi-srv-verifier-endpoint` |
| Docs techniques EUDI | `docs.eudi.dev` |
| ARF latest | `eu-digital-identity-wallet.github.io/eudi-doc-architecture-and-reference-framework` |
| Issuer de demo | `issuer.eudiw.dev` |
| Org GitHub complète | `github.com/eu-digital-identity-wallet` |