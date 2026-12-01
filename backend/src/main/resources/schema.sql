create table if not exists claim (
 id uuid primary key, version bigint not null, claimant varchar(60) not null, assignee varchar(60),
 market varchar(2) not null, currency varchar(3) not null, kind varchar(12) not null,
 incident_date date not null, description varchar(1500) not null, amount decimal(16,2) not null,
 reserve decimal(16,2), status varchar(24) not null, created_at timestamp with time zone not null,
 closed_at timestamp with time zone, reason varchar(1000), settlement decimal(16,2), question_id uuid
);
create table if not exists claim_entry (
 id uuid primary key, claim_id uuid references claim(id), position bigint not null,
 action varchar(40) not null, actor varchar(60) not null, detail varchar(1500) not null,
 occurred_at timestamp with time zone not null, question_id uuid, unique(claim_id,position)
);
create table if not exists decision_event (
 id uuid primary key, claim_id uuid not null unique references claim(id), claim_version bigint not null,
 outcome varchar(24) not null, occurred_at timestamp with time zone not null, sent boolean default false not null
);
create table if not exists claim_notice (
 id uuid primary key references decision_event(id), claim_id uuid not null unique references claim(id)
);
