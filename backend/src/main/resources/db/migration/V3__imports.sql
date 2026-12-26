create table supplier (
    tenant_id        uuid not null references tenant(id),
    id               uuid not null,
    name             text not null,
    mapping          text not null default '{}',
    image_permission boolean not null default false,
    permission_note  text,
    primary key (tenant_id, id)
);
create unique index supplier_name on supplier (tenant_id, lower(name));

create table store (
    tenant_id uuid not null references tenant(id),
    id        uuid not null,
    name      text not null,
    address   text not null default '',
    primary key (tenant_id, id)
);
create unique index store_name on store (tenant_id, lower(name));

create table import_batch (
    tenant_id   uuid not null,
    id          uuid not null,
    supplier_id uuid,
    file_name   text not null,
    created     integer not null,
    skipped     integer not null,
    created_by  uuid not null,
    created_at  timestamptz not null default now(),
    primary key (tenant_id, id),
    foreign key (tenant_id, supplier_id) references supplier (tenant_id, id),
    foreign key (tenant_id, created_by) references app_user (tenant_id, id)
);

alter table product add column supplier_id uuid, add column supplier_ref text, add column variant_group text,
    add column variant_label text, add column store_id uuid,
    add foreign key (tenant_id, supplier_id) references supplier (tenant_id, id),
    add foreign key (tenant_id, store_id) references store (tenant_id, id);
create unique index product_supplier_ref on product (tenant_id, supplier_id, supplier_ref) where supplier_ref is not null;
alter table product_image add column supplier_id uuid,
    add foreign key (tenant_id, supplier_id) references supplier (tenant_id, id);

do $$
declare t text;
begin
    foreach t in array array['supplier','store','import_batch'] loop
        execute format('alter table %I enable row level security', t);
        execute format('alter table %I force row level security', t);
        execute format('create policy tenant_isolation on %I using (tenant_id = nullif(current_setting(''app.tenant_id'', true), '''')::uuid) with check (tenant_id = nullif(current_setting(''app.tenant_id'', true), '''')::uuid)', t);
    end loop;
end $$;
grant select, insert, update on supplier, store to "${appRole}";
grant select, insert on import_batch to "${appRole}";
