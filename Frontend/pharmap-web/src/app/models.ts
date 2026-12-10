/** Contrats JSON exposés par la gateway (prescription-service, pharmacy-service, drug-catalog-service). */

export type PrescriptionStatus = 'PENDING' | 'VALIDATED' | 'REJECTED' | 'USED' | 'EXPIRED';

export interface PrescriptionLine {
  id: number;
  drugId: number;
  drugName: string;
  quantity: number;
  posology: string | null;
  reservedQuantity: number;
  remainingQuantity: number;
}

export interface Prescription {
  id: number;
  patientKeycloakId: string;
  pharmacyId: number;
  doctorName: string;
  issueDate: string;
  expiryDate: string;
  status: PrescriptionStatus;
  rejectionReason: string | null;
  createdAt: string;
  decidedAt: string | null;
  lines: PrescriptionLine[];
}

export interface LineRequest {
  drugId: number | null;
  quantity: number;
  posology: string;
}

export interface CreatePrescriptionRequest {
  pharmacyId: number;
  doctorName: string;
  issueDate: string;
  expiryDate: string;
  lines: LineRequest[];
}

export interface Pharmacy {
  id: number;
  name: string;
  city?: string;
  address?: string;
  phone?: string;
}

export interface Drug {
  id: number;
  brandName: string;
  dci?: string;
  dosage?: string;
  price?: number;
  status?: string;
}

export interface Quote {
  prescriptionId: number;
  total: number;
  lines: { drugId: number; drugName: string; quantity: number; unitPrice: number | null; lineTotal: number | null; withdrawn: boolean }[];
  warnings: string[];
}

export interface GenericsReport {
  prescriptionId: number;
  maxTotalSaving: number;
  suggestions: {
    prescribedDrugName: string;
    quantity: number;
    prescribedUnitPrice: number | null;
    options: { drugId: number; drugName: string; unitPrice: number; savingPerUnit: number; totalSaving: number }[];
  }[];
}

export interface Availability {
  targetPharmacyName: string;
  fullyAvailableAtTarget: boolean;
  linesAvailable: number;
  linesTotal: number;
  advice: string;
  lines: {
    drugName: string;
    remainingToServe: number;
    availableAtTarget: number;
    servedByTarget: boolean;
    alternatives: { name: string; city: string; available: number }[];
  }[];
}

export const STATUS_LABELS: Record<PrescriptionStatus, string> = {
  PENDING: 'En attente',
  VALIDATED: 'Validée',
  REJECTED: 'Rejetée',
  USED: 'Utilisée',
  EXPIRED: 'Expirée',
};
