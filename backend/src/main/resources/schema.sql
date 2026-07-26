-- The schema of the registrations table, applied at every startup by SchemaInitializer.
-- `if not exists` is what makes re-running it harmless -- and also what makes this NOT a
-- migration tool: MySQL will not pick up an edit to this file on a database that already
-- has the table, so after changing anything below you need `mise run db:reset`.
--
-- Boot's own SQL initialisation is deliberately not used. See SchemaInitializer.
--
-- The RPPS number, the SIRET number and the postal code are fixed-length CHAR of digits
-- rather than numbers: all three can begin with a zero and a numeric column would
-- silently eat it.
--
-- The allowed values of civility, profession and sector are deliberately not CHECK
-- constraints. RegistrationValidator is the single source of truth for them, so a bad
-- value is a 400 with a French message instead of a 500 out of MySQL. A CHECK here would
-- be a second copy of the list that `if not exists` could never update.
create table if not exists registrations (
	id bigint not null auto_increment,
	civility varchar(16) not null,
	last_name varchar(100) not null,
	first_name varchar(100) not null,
	email varchar(255) not null,
	phone varchar(20) not null,
	profession varchar(32) not null,
	rpps_number char(11) not null,
	practice_address varchar(255) not null,
	postal_code char(5) not null,
	city varchar(100) not null,
	siret_number char(14) not null,
	sector varchar(20) not null,
	-- Stored rather than assumed, so the consent is auditable after the fact.
	gdpr_consent boolean not null,
	-- datetime(6) rather than timestamp: no 2038 ceiling and no timezone conversion on
	-- read. MySQL stamps it, so the insert never mentions the column.
	created_at datetime(6) not null default current_timestamp(6),
	primary key (id),
	-- The RPPS number is the national identifier of a French practitioner, so it is the
	-- natural key and the thing a repeat submission collides on. Email is NOT unique: two
	-- practitioners sharing a cabinet mailbox is legitimate. Neither is the SIRET number,
	-- which belongs to the cabinet rather than to the practitioner.
	unique key uk_registrations_rpps_number (rpps_number)
);
