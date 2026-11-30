export type PlatformKind = "BROKER" | "CRYPTO_EXCHANGE" | "WALLET" | "MANUAL" | "OTHER";

export interface PlatformDto {
  id: string;
  code: string;
  name: string;
  kind: PlatformKind;
  supportsEquity: boolean;
  supportsMf: boolean;
  supportsCrypto: boolean;
  active: boolean;
  createdAt: string;
  updatedAt: string;
}

export interface CreatePlatformRequest {
  code: string;
  name: string;
  kind: PlatformKind;
  supportsEquity: boolean;
  supportsMf: boolean;
  supportsCrypto: boolean;
}

export type AccountStatus = "OPEN" | "CLOSED";

export interface InvestmentAccountDto {
  id: string;
  platformId: string;
  name: string;
  nativeCurrency: string;
  status: AccountStatus;
  historyIncomplete: boolean;
  notes: string | null;
  createdAt: string;
  updatedAt: string;
}

export interface CreateAccountRequest {
  platformId: string;
  name: string;
  nativeCurrency: string;
  historyIncomplete: boolean;
  notes?: string;
}

export type AssetClass =
  | "INDIAN_STOCK"
  | "US_STOCK"
  | "ETF"
  | "MUTUAL_FUND"
  | "CRYPTO"
  | "OTHER";

export interface AssetCategoryDto {
  id: string;
  code: string;
  name: string;
  description: string | null;
}

export interface AssetDto {
  id: string;
  categoryId: string | null;
  assetClass: AssetClass;
  symbol: string;
  name: string;
  quoteCurrency: string;
  isin: string | null;
  exchange: string | null;
  country: string | null;
  network: string | null;
  quantityPrecision: number;
  active: boolean;
}

export interface CreateAssetRequest {
  categoryId?: string;
  assetClass: AssetClass;
  symbol: string;
  name: string;
  quoteCurrency: string;
  isin?: string;
  exchange?: string;
  country?: string;
  network?: string;
  quantityPrecision?: number;
}

export interface MarketPriceDto {
  id: string;
  assetId: string;
  asOf: string;
  price: string;
  currency: string;
  source: "MANUAL" | "PROVIDER";
}

export interface UpsertMarketPriceRequest {
  assetId: string;
  asOf: string;
  price: string;
  currency: string;
}

export interface FxRateDto {
  id: string;
  baseCurrency: string;
  quoteCurrency: string;
  asOfDate: string;
  rate: string;
  source: string;
}

export interface UpsertFxRateRequest {
  baseCurrency: string;
  quoteCurrency: string;
  asOfDate: string;
  rate: string;
}
