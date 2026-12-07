-- Public health references describe services, not real hospital availability.
-- The application installs the project catalog after the initial account seed.
CREATE TABLE service_catalog_references (
 catalog_key VARCHAR(80) NOT NULL,
 source_key VARCHAR(48) NOT NULL,
 title VARCHAR(240) NOT NULL,
 publisher VARCHAR(120) NOT NULL,
 source_url VARCHAR(600) NOT NULL,
 scope_note VARCHAR(1000) NOT NULL,
 accessed_on DATE NOT NULL,
 PRIMARY KEY (catalog_key,source_key)
);
