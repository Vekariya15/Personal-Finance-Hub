CREATE TABLE platforms (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES users (id),
    code VARCHAR(32) NOT NULL,
    name VARCHAR(120) NOT NULL,
    kind VARCHAR(32) NOT NULL,
    supports_equity BOOLEAN NOT NULL DEFAULT TRUE,
    supports_mf BOOLEAN NOT NULL DEFAULT FALSE,
    supports_crypto BOOLEAN NOT NULL DEFAULT FALSE,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT platforms_user_code_key UNIQUE (user_id, code),
    CONSTRAINT platforms_kind_check CHECK (kind IN ('BROKER', 'CRYPTO_EXCHANGE', 'WALLET', 'MANUAL', 'OTHER'))
);

CREATE INDEX idx_platforms_user_id ON platforms (user_id);

CREATE TABLE accounts (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES users (id),
    platform_id UUID NOT NULL REFERENCES platforms (id),
    name VARCHAR(120) NOT NULL,
    native_currency VARCHAR(8) NOT NULL,
    status VARCHAR(16) NOT NULL DEFAULT 'OPEN',
    history_incomplete BOOLEAN NOT NULL DEFAULT FALSE,
    notes TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT accounts_user_platform_name_key UNIQUE (user_id, platform_id, name),
    CONSTRAINT accounts_status_check CHECK (status IN ('OPEN', 'CLOSED'))
);

CREATE INDEX idx_accounts_user_id ON accounts (user_id);
CREATE INDEX idx_accounts_platform_id ON accounts (platform_id);

CREATE TABLE asset_categories (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES users (id),
    code VARCHAR(32) NOT NULL,
    name VARCHAR(120) NOT NULL,
    description TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT asset_categories_user_code_key UNIQUE (user_id, code)
);

CREATE INDEX idx_asset_categories_user_id ON asset_categories (user_id);

CREATE TABLE assets (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES users (id),
    category_id UUID REFERENCES asset_categories (id),
    asset_class VARCHAR(32) NOT NULL,
    symbol VARCHAR(64) NOT NULL,
    name VARCHAR(200) NOT NULL,
    quote_currency VARCHAR(8) NOT NULL,
    isin VARCHAR(12),
    exchange VARCHAR(32),
    country VARCHAR(64),
    network VARCHAR(64),
    quantity_precision SMALLINT NOT NULL DEFAULT 8,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT assets_class_check CHECK (
        asset_class IN ('INDIAN_STOCK', 'US_STOCK', 'ETF', 'MUTUAL_FUND', 'CRYPTO', 'OTHER')
    ),
    CONSTRAINT assets_qty_precision_check CHECK (quantity_precision >= 0 AND quantity_precision <= 8)
);

CREATE INDEX idx_assets_user_id ON assets (user_id);
CREATE UNIQUE INDEX idx_assets_user_unique_instrument
    ON assets (user_id, symbol, COALESCE(exchange, ''), COALESCE(network, ''), quote_currency);

CREATE TABLE asset_identifiers (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES users (id),
    asset_id UUID NOT NULL REFERENCES assets (id),
    platform_id UUID REFERENCES platforms (id),
    external_symbol VARCHAR(64) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT asset_identifiers_unique UNIQUE (user_id, asset_id, platform_id, external_symbol)
);

CREATE TABLE market_prices (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES users (id),
    asset_id UUID NOT NULL REFERENCES assets (id),
    as_of TIMESTAMPTZ NOT NULL,
    price NUMERIC(20, 8) NOT NULL,
    currency VARCHAR(8) NOT NULL,
    source VARCHAR(32) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT market_prices_price_non_neg CHECK (price >= 0),
    CONSTRAINT market_prices_source_check CHECK (source IN ('MANUAL', 'PROVIDER')),
    CONSTRAINT market_prices_unique UNIQUE (user_id, asset_id, as_of, source)
);

CREATE INDEX idx_market_prices_asset_asof ON market_prices (user_id, asset_id, as_of DESC);

CREATE TABLE fx_rates (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES users (id),
    base_ccy VARCHAR(8) NOT NULL,
    quote_ccy VARCHAR(8) NOT NULL,
    as_of_date DATE NOT NULL,
    rate NUMERIC(20, 8) NOT NULL,
    source VARCHAR(32) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT fx_rates_rate_positive CHECK (rate > 0),
    CONSTRAINT fx_rates_unique UNIQUE (user_id, base_ccy, quote_ccy, as_of_date, source)
);

CREATE INDEX idx_fx_rates_lookup ON fx_rates (user_id, base_ccy, quote_ccy, as_of_date DESC);
