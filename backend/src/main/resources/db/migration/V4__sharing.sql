create table collection (
    tenant_id   uuid not null references tenant(id),
    id          uuid not null,
    name        text not null,
    template    text not null check (template in ('GRID','LIST','PRICELIST')),
    product_ids uuid[] not null,
    created_at  timestamptz not null default now(),
    primary key (tenant_id, id)
);

create table customer (
    tenant_id         uuid not null references tenant(id),
    id                uuid not null,
    name              text not null,
    phone             text not null,
    marketing_consent boolean not null default false,
    created_at        timestamptz not null default now(),
    primary key (tenant_id, id),
    unique (tenant_id, phone)
);

-- Every change of consent is kept, with where it came from.
create table consent_event (
    tenant_id   uuid not null,
    id          bigint generated always as identity,
    customer_id uuid not null,
    granted     boolean not null,
    source      text not null,
    user_id     uuid,
    at          timestamptz not null default clock_timestamp(),
    primary key (tenant_id, id),
    foreign key (tenant_id, customer_id) references customer (tenant_id, id)
);

do $$
declare t text;
begin
    foreach t in array array['collection','customer','consent_event'] loop
        execute format('alter table %I enable row level security', t);
        execute format('alter table %I force row level security', t);
        execute format('create policy tenant_isolation on %I using (tenant_id = nullif(current_setting(''app.tenant_id'', true), '''')::uuid) with check (tenant_id = nullif(current_setting(''app.tenant_id'', true), '''')::uuid)', t);
    end loop;
end $$;
grant select, insert, delete on collection to "${appRole}";
grant select, insert, update on customer to "${appRole}";
grant select, insert on consent_event to "${appRole}";
