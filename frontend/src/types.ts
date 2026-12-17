export type Role = "TENANT_ADMIN" | "SALES_MANAGER" | "SALES_REP" | "READ_ONLY";
export type PlanTier = "FREE" | "PRO" | "ENTERPRISE";
export type User = {
  id: string;
  tenantId: string;
  tenantSlug: string;
  email: string;
  fullName: string;
  role: Role;
  planTier: PlanTier;
  active: boolean;
};
export type AuthResponse = {
  accessToken: string;
  refreshToken: string;
  tokenType: string;
  expiresInSeconds: number;
  user: User;
};
export type CursorPage<T> = { items: T[]; nextCursor: string | null };
export type CrmObject = "accounts" | "contacts" | "leads" | "opportunities";
export type Account = {
  id: string;
  name: string;
  industry?: string;
  website?: string;
  phone?: string;
  annualRevenue?: number;
  employeeCount?: number;
  billingCity?: string;
  billingCountry?: string;
  customFields?: Record<string, unknown>;
};
export type Contact = {
  id: string;
  accountId?: string;
  firstName: string;
  lastName: string;
  email?: string;
  phone?: string;
  title?: string;
  customFields?: Record<string, unknown>;
};
export type Lead = {
  id: string;
  firstName: string;
  lastName: string;
  email?: string;
  phone?: string;
  company: string;
  title?: string;
  source?: string;
  status: "NEW" | "CONTACTED" | "QUALIFIED" | "UNQUALIFIED" | "CONVERTED";
  customFields?: Record<string, unknown>;
};
export type Opportunity = {
  id: string;
  accountId: string;
  primaryContactId?: string;
  name: string;
  stage:
    | "PROSPECTING"
    | "QUALIFICATION"
    | "PROPOSAL"
    | "NEGOTIATION"
    | "CLOSED_WON"
    | "CLOSED_LOST";
  amount?: number;
  probability: number;
  closeDate?: string;
  description?: string;
  customFields?: Record<string, unknown>;
};
export type CustomFieldDefinition = {
  id: string;
  objectType: string;
  fieldKey: string;
  label: string;
  fieldType: "TEXT" | "NUMBER" | "DATE" | "BOOLEAN" | "PICKLIST";
  required: boolean;
  picklistOptions?: string[];
  validationRules?: Record<string, unknown>;
};
export type ImportJob = {
  id: string;
  status: "QUEUED" | "PROCESSING" | "COMPLETED" | "FAILED";
  rowsTotal: number;
  rowsSucceeded: number;
  rowsFailed: number;
  createdAt: string;
  completedAt?: string;
  errors: { rowNumber: number; code: string; message: string }[];
};
