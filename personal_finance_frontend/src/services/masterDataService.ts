import { api, fetchCsrf } from "@/lib/api";
import type {
  AssetCategoryDto,
  AssetDto,
  CreateAccountRequest,
  CreateAssetRequest,
  CreatePlatformRequest,
  FxRateDto,
  InvestmentAccountDto,
  MarketPriceDto,
  PlatformDto,
  UpsertFxRateRequest,
  UpsertMarketPriceRequest,
} from "@/types/masterData";

export async function listPlatforms(): Promise<PlatformDto[]> {
  const { data } = await api.get<PlatformDto[]>("/platforms");
  return data;
}

export async function createPlatform(payload: CreatePlatformRequest): Promise<PlatformDto> {
  await fetchCsrf();
  const { data } = await api.post<PlatformDto>("/platforms", payload);
  return data;
}

export async function seedDefaultPlatforms(): Promise<PlatformDto[]> {
  await fetchCsrf();
  const { data } = await api.post<PlatformDto[]>("/platforms/defaults");
  return data;
}

export async function listAccounts(): Promise<InvestmentAccountDto[]> {
  const { data } = await api.get<InvestmentAccountDto[]>("/accounts");
  return data;
}

export async function createAccount(payload: CreateAccountRequest): Promise<InvestmentAccountDto> {
  await fetchCsrf();
  const { data } = await api.post<InvestmentAccountDto>("/accounts", payload);
  return data;
}

export async function listAssetCategories(): Promise<AssetCategoryDto[]> {
  const { data } = await api.get<AssetCategoryDto[]>("/asset-categories");
  return data;
}

export async function listAssets(): Promise<AssetDto[]> {
  const { data } = await api.get<AssetDto[]>("/assets");
  return data;
}

export async function createAsset(payload: CreateAssetRequest): Promise<AssetDto> {
  await fetchCsrf();
  const { data } = await api.post<AssetDto>("/assets", payload);
  return data;
}

export async function listMarketPrices(assetId?: string): Promise<MarketPriceDto[]> {
  const { data } = await api.get<MarketPriceDto[]>("/market-prices", {
    params: assetId ? { assetId } : undefined,
  });
  return data;
}

export async function upsertMarketPrice(payload: UpsertMarketPriceRequest): Promise<MarketPriceDto> {
  await fetchCsrf();
  const { data } = await api.put<MarketPriceDto>("/market-prices", payload);
  return data;
}

export async function listFxRates(): Promise<FxRateDto[]> {
  const { data } = await api.get<FxRateDto[]>("/fx-rates");
  return data;
}

export async function upsertFxRate(payload: UpsertFxRateRequest): Promise<FxRateDto> {
  await fetchCsrf();
  const { data } = await api.put<FxRateDto>("/fx-rates", payload);
  return data;
}
