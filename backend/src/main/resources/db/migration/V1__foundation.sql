-- Identity tables are read before a tenant is known (login, session lookup), so they are not under RLS;
-- every query on them filters by tenant or by an unguessable token hash.
create table tenant (
    id            uuid primary key,
    name          text not null,
    slug          text not null unique,
    currency      char(3) not null default 'INR',
    time_zone     text not null default 'Asia/Kolkata',
    whatsapp      text,
    catalogue_on  boolean not null default false,
    product_limit integer not null default 25000,
    next_sku      bigint not null default 1,
    created_at    timestamptz not null default now()
);

create table app_user (
    id              uuid primary key,
    tenant_id       uuid not null references tenant(id),
    email           text not null,
    full_name       text not null,
    password_hash   text not null,
    role            text not null check (role in ('OWNER','MANAGER','REVIEWER','OPERATOR')),
    active          boolean not null default true,
    failed_attempts integer not null default 0,
    locked_until    timestamptz,
    created_at      timestamptz not null default now(),
    unique (tenant_id, id)
);
create unique index app_user_email on app_user (lower(email));

create table user_session (
    token_hash text primary key,
    user_id    uuid not null references app_user(id) on delete cascade,
    created_at timestamptz not null default now(),
    expires_at timestamptz not null
);
create index user_session_user on user_session (user_id);

-- Tenant-owned business data. Composite foreign keys stop a row from pointing at another tenant's row,
-- which row-level security alone does not prevent.
create table category (
    tenant_id uuid not null references tenant(id),
    id        uuid not null,
    name      text not null,
    primary key (tenant_id, id)
);
create unique index category_name on category (tenant_id, lower(name));

create table product (
    tenant_id      uuid not null references tenant(id),
    id             uuid not null,
    client_ref     uuid not null,
    sku            text not null,
    barcode        text,
    title          text not null default '',
    description    text not null default '',
    category_id    uuid,
    mrp            numeric(12,2) check (mrp >= 0),
    selling_price  numeric(12,2) check (selling_price >= 0),
    cost_price     numeric(12,2) check (cost_price >= 0),
    location_code  text,
    status         text not null default 'DRAFT'
                   check (status in ('DRAFT','VERIFICATION_PENDING','CORRECTION_REQUIRED','APPROVED','PUBLISHED','ARCHIVED')),
    status_reason  text,
    stock_verified boolean not null default false,
    stock_qty      integer not null default 0 check (stock_qty >= 0),
    version        integer not null default 0,
    created_by     uuid not null,
    created_at     timestamptz not null default now(),
    updated_at     timestamptz not null default now(),
    published_at   timestamptz,
    primary key (tenant_id, id),
    unique (tenant_id, sku),
    unique (tenant_id, client_ref),
    foreign key (tenant_id, category_id) references category (tenant_id, id),
    foreign key (tenant_id, created_by) references app_user (tenant_id, id)
);
create unique index product_barcode on product (tenant_id, barcode) where barcode is not null;
create index product_status on product (tenant_id, status, updated_at desc);

create table product_image (
    tenant_id    uuid not null,
    id           uuid not null,
    product_id   uuid not null,
    content_type text not null,
    width        integer not null,
    height       integer not null,
    byte_size    bigint not null,
    sha256       char(64) not null,
    created_at   timestamptz not null default now(),
    primary key (tenant_id, id),
    unique (tenant_id, product_id, sha256),
    foreign key (tenant_id, product_id) references product (tenant_id, id)
);

create table stock_movement (
    tenant_id  uuid not null,
    id         uuid not null,
    product_id uuid not null,
    delta      integer not null,
    balance    integer not null check (balance >= 0),
    kind       text not null check (kind in ('OPENING','RECEIPT','ADJUSTMENT','DAMAGE','RETURN')),
    reason     text,
    request_id uuid not null,
    user_id    uuid not null,
    created_at timestamptz not null default clock_timestamp(),
    primary key (tenant_id, id),
    unique (tenant_id, request_id),
    foreign key (tenant_id, product_id) references product (tenant_id, id),
    foreign key (tenant_id, user_id) references app_user (tenant_id, id)
);
create index stock_movement_product on stock_movement (tenant_id, product_id, created_at desc);

create table work_task (
    tenant_id     uuid not null references tenant(id),
    id            uuid not null,
    title         text not null,
    location_code text,
    assignee_id   uuid not null,
    target_count  integer check (target_count > 0),
    due_date      date,
    status        text not null default 'OPEN' check (status in ('OPEN','DONE','CANCELLED')),
    created_at    timestamptz not null default now(),
    primary key (tenant_id, id),
    foreign key (tenant_id, assignee_id) references app_user (tenant_id, id)
);

create table audit_event (
    tenant_id uuid not null references tenant(id),
    id        bigint generated always as identity,
    user_id   uuid,
    action    text not null,
    entity_id uuid,
    detail    text,
    at        timestamptz not null default clock_timestamp(),
    primary key (tenant_id, id)
);
create index audit_event_entity on audit_event (tenant_id, entity_id, id desc);

do $$
declare t text;
begin
    foreach t in array array['category','product','product_image','stock_movement','work_task','audit_event'] loop
        execute format('alter table %I enable row level security', t);
        execute format('alter table %I force row level security', t);
        execute format('create policy tenant_isolation on %I using (tenant_id = nullif(current_setting(''app.tenant_id'', true), '''')::uuid) with check (tenant_id = nullif(current_setting(''app.tenant_id'', true), '''')::uuid)', t);
    end loop;
end $$;

grant usage on schema public to "${appRole}";
grant select, insert, update on tenant, app_user, category, product, work_task to "${appRole}";
grant select, insert, delete on user_session, product_image to "${appRole}";
-- The stock ledger and the audit trail are append-only for the application.
grant select, insert on stock_movement, audit_event to "${appRole}";
