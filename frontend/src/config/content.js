// Textes de présentation. Les témoignages sont des exemples de démonstration.
// Témoignages : photos réelles (Unsplash, licence libre), avis variés et nuancés.
const face = (id) => `https://images.unsplash.com/photo-${id}?w=160&h=160&fit=crop&crop=faces&q=80`;
export const TESTIMONIALS = {
  hotelhub: [
    { name: "Mireille Ngo Ndjock", city: "Douala", who: "Comptable, voyage d'affaires", photo: face("1758876202789-7f1388c96e01"), rating: 5, when: "Octobre 2026", text: "Réservé la veille pour un séminaire à Akwa. La chambre était prête à mon arrivée tardive et la réception m'avait gardé un dîner. Je repasse par HotelHub pour chaque mission." },
    { name: "Ibrahim Moussa", city: "Garoua", who: "Ingénieur, en mission à Yaoundé", photo: face("1614023342667-6f060e9d1e04"), rating: 4, when: "Septembre 2026", text: "Très bon rapport qualité-prix à Bastos. Le wifi a coupé deux fois le soir, mais l'hôtel m'a répondu en dix minutes par la messagerie. Le reçu m'a servi pour ma note de frais." },
    { name: "Grace Ekane", city: "Limbé", who: "Mariée en juillet", photo: face("1618298363483-e31a31f1a1e2"), rating: 5, when: "Juillet 2026", text: "Nous avons privatisé l'hôtel de Kribi pour notre mariage : 40 invités, toutes les chambres pour nous. Le directeur a tout organisé avec nous par messages, sans un seul déplacement." },
    { name: "Jean-Pierre Fotso", city: "Bafoussam", who: "Retraité, en famille", photo: face("1612720572242-fefde96650f6"), rating: 4, when: "Août 2026", text: "J'avais peur de payer en ligne, mais MTN Mobile Money est passé en une minute. La chambre familiale était spacieuse ; le petit-déjeuner pourrait être plus varié." },
  ],
  "house-renting": [
    { name: "Aïcha Bello", city: "Ngaoundéré", who: "Mère de trois enfants", photo: face("1530785602389-07594beb8b73"), rating: 5, when: "Août 2026", text: "Une maison à Kribi pour toute la famille, à deux pas de la plage. L'acompte de 50 % nous a laissé le temps de souffler. Les enfants veulent déjà y retourner." },
    { name: "Serge Mbarga", city: "Paris (diaspora)", who: "De retour au pays pour les fêtes", photo: face("1659422440915-d516c6dc932e"), rating: 5, when: "Décembre 2025", text: "Plutôt que de loger chez la famille, j'ai loué un appartement à Bonapriso. L'hôte était joignable à toute heure et le groupe électrogène a sauvé nos soirées." },
    { name: "Clarisse Tchoumi", city: "Yaoundé", who: "Week-end entre amies", photo: face("1611432579699-484f7990b127"), rating: 4, when: "Mai 2026", text: "La villa correspondait aux photos et la cuisine était bien équipée. Petit bémol : l'eau chaude tardait le matin. Mais pour six, c'était bien moins cher qu'un hôtel." },
    { name: "Thomas Keller", city: "Genève", who: "Expatrié, deux mois à Douala", photo: face("1522529599102-193c0d76b5b6"), rating: 5, when: "Mars 2026", text: "Ce qui m'a rassuré : l'identité de l'hôte vérifiée et l'adresse exacte reçue dès la confirmation. J'ai prolongé mon séjour d'un mois sans aucune difficulté." },
  ],
  "room-renting": [
    { name: "Hélène Abena", city: "Ebolowa", who: "Étudiante en voyage", photo: face("1757649734013-705dd6456c02"), rating: 5, when: "Septembre 2026", text: "Chez Fatima à Maroua, j'ai appris à préparer le thé à la menthe et dormi comme jamais. La participation aux charges était modeste ; l'accueil, lui, inestimable." },
    { name: "Mama Odette Nkeng", city: "Buea", who: "Hôtesse depuis 2025", photo: face("1786529746013-e811537b060f"), rating: 5, when: "Juin 2026", text: "J'ouvre ma maison aux voyageurs depuis un an. Je choisis qui j'accueille après avoir lu leur présentation, et chacun repart avec une recette de ma cuisine." },
    { name: "Arnaud Nana", city: "Dschang", who: "Photographe", photo: face("1562173650-f61426fbe683"), rating: 4, when: "Avril 2026", text: "La randonnée vers les chutes avec mon hôte valait le voyage. La chambre était simple, sans climatisation, mais propre et pleine de charme." },
    { name: "Béatrice Ondoa", city: "Montréal (diaspora)", who: "Retour aux sources", photo: face("1747848214256-34a8cd21abac"), rating: 5, when: "Janvier 2026", text: "Je voulais retrouver le Cameroun de mon enfance. À Foumban, la famille qui m'a reçue m'a emmenée au palais du Sultan et au marché. On arrive invitée, on repart de la famille." },
  ],
};
export const SERVICES = {
  hotelhub: [
    { icon: "search", title: "Trouver le bon hôtel", text: "Recherche par ville, dates, équipements, note et distance." },
    { icon: "calendar", title: "Disponibilités en direct", text: "Seules les chambres libres à vos dates sont réservables." },
    { icon: "crown", title: "Privatiser un hôtel", text: "Réservez tout l'établissement pour un mariage, un séminaire ou un groupe." },
    { icon: "message", title: "Écrire à l'hôtel", text: "Posez vos questions au directeur avant et pendant votre séjour." },
    { icon: "file", title: "Reçu de réservation", text: "Téléchargez un reçu pour chaque séjour." },
    { icon: "star", title: "Avis vérifiés", text: "Seuls les clients ayant terminé leur séjour peuvent noter." },
  ],
  "house-renting": [
    { icon: "search", title: "Recherche selon vos envies", text: "Indiquez vos préférences : les maisons les plus proches de vos souhaits passent en premier." },
    { icon: "smartphone", title: "Plusieurs moyens de paiement", text: "Orange Money, MTN, carte, espèces ou porte-monnaie." },
    { icon: "wallet", title: "Paiements suivis", text: "Paiements en attente, en cours et historique au même endroit ; remboursements dans votre porte-monnaie." },
    { icon: "banknote", title: "Acompte de 50 %", text: "Payez la moitié maintenant et le reste à l'arrivée." },
    { icon: "repeat", title: "Modifier ou annuler", text: "Changez vos dates avant le paiement, ou annulez avec un remboursement selon le délai." },
    { icon: "house", title: "Devenir hôte", text: "Publiez votre maison et suivez vos gains." },
  ],
  "room-renting": [
    { icon: "hand-heart", title: "Participation aux charges", text: "Pas un loyer : une contribution à l'eau, l'électricité et aux repas partagés, connue avant d'envoyer votre demande." },
    { icon: "sparkles", title: "Affinités", text: "Vos centres d'intérêt vous rapprochent des bons hôtes." },
    { icon: "clock", title: "24 h + 24 h", text: "L'hôte a 24 heures pour accepter ; vous avez ensuite 24 heures pour payer et confirmer." },
    { icon: "house", title: "Maison ou chambre", text: "Réservez toute la maison ou seulement les chambres voulues." },
    { icon: "compass", title: "Expériences offertes", text: "Ateliers, randonnées et repas proposés par votre hôte." },
    { icon: "shield", title: "Confiance", text: "Identités vérifiées des deux côtés, avis modérés, adresse exacte donnée à la confirmation." },
  ],
};
export const ABOUT = {
  hotelhub: ["Réinventer la découverte hôtelière", "HotelHub est né d'une conviction simple : trouver et réserver le bon hôtel doit être simple et accessible à tous. Nous relions les voyageurs à des hôtels vérifiés, avec des disponibilités en direct."],
  "house-renting": ["Le monde, une maison à la fois", "House Renting reprend l'esprit de KamerStay : des logements entiers, proposés par des hôtes identifiés, partout au Cameroun. Vous gagnez en espace, en calme et en liberté."],
  "room-renting": ["Ta maison est chez moi", "Room Renting reprend l'esprit de Loomdaah : l'entraide. Des familles ouvrent leur porte, partagent leur table et leur culture. Ici, l'accueil n'est pas une vente : le voyageur participe simplement aux charges de la maison."],
};
