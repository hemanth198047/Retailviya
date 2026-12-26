alter table product add column brand text;

alter table shop_order alter column customer_id drop not null,
    add column channel text not null default 'SHOP',
    add column external_ref text;
create unique index shop_order_external on shop_order (tenant_id, channel, external_ref) where external_ref is not null;

create table channel_event (
    tenant_id uuid not null references tenant(id),
    id        bigint generated always as identity,
    channel   text not null,
    action    text not null check (action in ('FEED','ORDERS')),
    included  integer not null,
    problems  integer not null,
    at        timestamptz not null default clock_timestamp(),
    primary key (tenant_id, id)
);
alter table channel_event enable row level security;
alter table channel_event force row level security;
create policy tenant_isolation on channel_event using (tenant_id = nullif(current_setting('app.tenant_id', true), '')::uuid)
    with check (tenant_id = nullif(current_setting('app.tenant_id', true), '')::uuid);
grant select, insert on channel_event to "${appRole}";
