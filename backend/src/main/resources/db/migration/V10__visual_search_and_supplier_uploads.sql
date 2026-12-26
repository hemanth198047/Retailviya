alter table product_image add column phash bigint;
grant update (phash) on product_image to "${appRole}";

create table supplier_link (
    tenant_id   uuid not null,
    supplier_id uuid not null,
    token_hash  text not null,
    expires_at  timestamptz not null,
    primary key (tenant_id, supplier_id),
    foreign key (tenant_id, supplier_id) references supplier (tenant_id, id)
);
create table supplier_upload (
    tenant_id   uuid not null,
    id          uuid not null,
    supplier_id uuid not null,
    file_name   text not null,
    content     bytea not null,
    at          timestamptz not null default now(),
    primary key (tenant_id, id),
    foreign key (tenant_id, supplier_id) references supplier (tenant_id, id)
);
do $$
declare t text;
begin
    foreach t in array array['supplier_link','supplier_upload'] loop
        execute format('alter table %I enable row level security', t);
        execute format('alter table %I force row level security', t);
        execute format('create policy tenant_isolation on %I using (tenant_id = nullif(current_setting(''app.tenant_id'', true), '''')::uuid) with check (tenant_id = nullif(current_setting(''app.tenant_id'', true), '''')::uuid)', t);
    end loop;
end $$;
grant select, insert, update, delete on supplier_link to "${appRole}";
grant select, insert, delete on supplier_upload to "${appRole}";
