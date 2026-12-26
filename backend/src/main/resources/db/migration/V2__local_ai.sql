-- Workers are looked up by token before a tenant is known, like sessions, so this table is not under RLS.
create table ai_worker (
    id         uuid primary key,
    tenant_id  uuid not null references tenant(id),
    name       text not null,
    token_hash text not null unique,
    capabilities text not null default '',
    gpu        text,
    created_at timestamptz not null default now(),
    last_seen  timestamptz,
    revoked    boolean not null default false
);
create index ai_worker_tenant on ai_worker (tenant_id);

alter table product_image add column use_cutout boolean not null default false;

create table ai_job (
    tenant_id   uuid not null,
    id          uuid not null,
    kind        text not null check (kind in ('PHOTO','DESCRIBE')),
    product_id  uuid not null,
    image_id    uuid,
    status      text not null default 'QUEUED' check (status in ('QUEUED','RUNNING','DONE','FAILED','CANCELLED')),
    attempts    integer not null default 0,
    run_after   timestamptz not null default now(),
    worker_id   uuid,
    lease_until timestamptz,
    error       text,
    duration_ms integer,
    created_at  timestamptz not null default clock_timestamp(),
    finished_at timestamptz,
    primary key (tenant_id, id),
    foreign key (tenant_id, product_id) references product (tenant_id, id),
    foreign key (tenant_id, image_id) references product_image (tenant_id, id) on delete cascade
);
-- One waiting or running job per piece of work.
create unique index ai_job_open_photo on ai_job (tenant_id, image_id) where kind = 'PHOTO' and status in ('QUEUED','RUNNING');
create unique index ai_job_open_describe on ai_job (tenant_id, product_id) where kind = 'DESCRIBE' and status in ('QUEUED','RUNNING');
create index ai_job_queue on ai_job (tenant_id, status, run_after);

create table image_analysis (
    tenant_id      uuid not null,
    image_id       uuid not null,
    sharpness      real not null,
    brightness     real not null,
    issues         text not null default '',
    ocr_text       text not null default '',
    has_cutout     boolean not null default false,
    cutout_warning text,
    created_at     timestamptz not null default now(),
    primary key (tenant_id, image_id),
    foreign key (tenant_id, image_id) references product_image (tenant_id, id) on delete cascade
);

-- AI output is only ever a proposal. A person decides whether it reaches the product.
create table ai_suggestion (
    tenant_id  uuid not null,
    id         uuid not null,
    product_id uuid not null,
    field      text not null check (field in ('title','description','category','mrp')),
    value      text not null,
    source     text not null,
    status     text not null default 'PENDING' check (status in ('PENDING','ACCEPTED','REJECTED','SUPERSEDED')),
    decided_by uuid,
    decided_at timestamptz,
    created_at timestamptz not null default clock_timestamp(),
    primary key (tenant_id, id),
    foreign key (tenant_id, product_id) references product (tenant_id, id)
);
create index ai_suggestion_product on ai_suggestion (tenant_id, product_id, status);

do $$
declare t text;
begin
    foreach t in array array['ai_job','image_analysis','ai_suggestion'] loop
        execute format('alter table %I enable row level security', t);
        execute format('alter table %I force row level security', t);
        execute format('create policy tenant_isolation on %I using (tenant_id = nullif(current_setting(''app.tenant_id'', true), '''')::uuid) with check (tenant_id = nullif(current_setting(''app.tenant_id'', true), '''')::uuid)', t);
    end loop;
end $$;

grant select, insert, update on ai_worker, ai_job, image_analysis, ai_suggestion to "${appRole}";
grant update (use_cutout) on product_image to "${appRole}";
