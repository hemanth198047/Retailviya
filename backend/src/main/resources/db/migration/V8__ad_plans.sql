create table ad_plan (
    tenant_id   uuid not null references tenant(id),
    id          uuid not null,
    name        text not null,
    platform    text not null,
    product_id  uuid,
    copy        text not null,
    budget      numeric(12,2) not null check (budget > 0),
    starts_on   date not null,
    ends_on     date not null check (ends_on >= starts_on),
    status      text not null default 'DRAFT' check (status in ('DRAFT','APPROVED','FINISHED','CANCELLED')),
    approved_by uuid,
    approved_at timestamptz,
    spent       numeric(12,2) check (spent >= 0),
    enquiries   integer check (enquiries >= 0),
    orders      integer check (orders >= 0),
    created_at  timestamptz not null default now(),
    primary key (tenant_id, id),
    foreign key (tenant_id, product_id) references product (tenant_id, id),
    foreign key (tenant_id, approved_by) references app_user (tenant_id, id)
);
alter table ad_plan enable row level security;
alter table ad_plan force row level security;
create policy tenant_isolation on ad_plan using (tenant_id = nullif(current_setting('app.tenant_id', true), '')::uuid)
    with check (tenant_id = nullif(current_setting('app.tenant_id', true), '')::uuid);
grant select, insert, update on ad_plan to "${appRole}";
