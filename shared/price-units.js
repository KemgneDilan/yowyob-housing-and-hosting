// Règles propres à chaque service, partagées par le site et l'API.
//   publicPrices : prix affiché sur les annonces ; sinon il n'apparaît qu'à la dernière étape.
//   wallet : les gains de l'hôte vont dans son porte-monnaie (commission prélevée).
//   answerHours / payHours : délai de réponse de l'hôte, puis délai de paiement du voyageur.
//   hiddenLocation : position approximative tant que le séjour n'est pas confirmé.
export const RULES = {
  // Hôtel : on réserve, on paie, l'hôtel accepte, puis clôture le séjour.
  hotelhub: { firstStatus: "UNPAID", publicPrices: true, paid: true, wallet: false, deposit: false, answerHours: 0, payHours: 0, hiddenLocation: false },
  // Maisons entières : on paie (total ou acompte) et c'est confirmé. Prix montré seulement au paiement.
  "house-renting": { firstStatus: "UNPAID", publicPrices: false, paid: true, wallet: true, deposit: true, answerHours: 0, payHours: 0, hiddenLocation: true },
  // Chambres d'hôtes : demande, l'hôte a 24 h pour accepter, puis le voyageur a 24 h pour payer
  // sa participation aux charges (ce n'est pas un loyer). Montant montré au récapitulatif de la demande.
  "room-renting": { firstStatus: "PENDING", publicPrices: false, paid: true, wallet: true, deposit: false, answerHours: 24, payHours: 24, hiddenLocation: true },
};
export const isPlatform = (p) => typeof p === "string" && Object.hasOwn(RULES, p);

/** Statuts qui bloquent le logement. */
export const BLOCKING = ["PENDING", "UNPAID", "PAID", "CONFIRMED"];
export const FINAL = ["COMPLETED", "CANCELLED", "REFUSED", "EXPIRED"];

export const INTERESTS = ["cuisine local", "randonnée", "lecture", "musique", "art", "cinéma", "voyages", "langues", "sport", "photographie", "nature", "culture", "artisanat", "traditions", "danse", "agriculture bio"];
export const HOUSE_TYPES = ["Villa", "Maison", "Appartement", "Duplex", "Bungalow", "Studio", "Suite", "Chambre double", "Dortoir", "Case traditionnelle"];
export const ROOM_TYPES = ["Maison d'Hôtes", "Chambre d'Hôte", "Gîte d'Hôtes", "Chalet d'Hôtes"];
export const HOTEL_TYPES = ["Simple", "Double", "Familiale", "Suite", "Junior Suite", "Suite Présidentielle", "Chambre Standard", "Chambre Supérieure", "Chambre Deluxe"];
export const TYPES = { hotelhub: HOTEL_TYPES, "house-renting": HOUSE_TYPES, "room-renting": ROOM_TYPES };
export const AMENITIES = ["Wifi", "Climatisation", "TV", "Minibar", "Piscine", "Parking", "Restaurant", "Gym", "Spa", "Bar", "Jardin", "Terrasse", "Cuisine équipée", "Eau chaude", "Groupe électrogène", "Forage", "Gardiennage 24h/24", "Petit-déjeuner", "Repas partagés"];
export const FEATURES = ["Vue mer", "Vue montagne", "Calme", "Centre-ville", "Bord de plage", "Accessible PMR", "Animaux acceptés", "Non-fumeur", "Idéal familles", "Idéal télétravail"];
export const PAY_METHODS = {
  hotelhub: ["ORANGE", "MTN", "CARD"],
  "house-renting": ["ORANGE", "MTN", "CARD", "CASH", "WALLET"],
  "room-renting": ["ORANGE", "MTN", "CARD", "WALLET"],
};
/** Rayon (mètres) du cercle montré à la place de l'adresse exacte. */
export const HIDDEN_RADIUS = 600;
/** Temps de nettoyage par défaut après chaque départ (minutes). */
export const DEFAULT_CLEANING = 60;
