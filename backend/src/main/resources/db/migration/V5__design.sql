create table brand (
    tenant_id     uuid primary key references tenant(id),
    primary_color text not null,
    accent_color  text not null,
    tagline       text not null default '',
    logo          text
);

create table design (
    tenant_id  uuid not null references tenant(id),
    id         uuid not null,
    kind       text not null check (kind in ('POSTER','VIDEO')),
    name       text not null,
    data       text not null,
    updated_at timestamptz not null default now(),
    primary key (tenant_id, id)
);

create table calendar_entry (
    tenant_id uuid not null references tenant(id),
    id        uuid not null,
    campaign  text not null default '',
    on_date   date not null,
    channel   text not null,
    caption   text not null,
    done      boolean not null default false,
    primary key (tenant_id, id)
);

do $$
declare t text;
begin
    foreach t in array array['brand','design','calendar_entry'] loop
        execute format('alter table %I enable row level security', t);
        execute format('alter table %I force row level security', t);
        execute format('create policy tenant_isolation on %I using (tenant_id = nullif(current_setting(''app.tenant_id'', true), '''')::uuid) with check (tenant_id = nullif(current_setting(''app.tenant_id'', true), '''')::uuid)', t);
    end loop;
end $$;
grant select, insert, update on brand to "${appRole}";
grant select, insert, update, delete on design, calendar_entry to "${appRole}";
