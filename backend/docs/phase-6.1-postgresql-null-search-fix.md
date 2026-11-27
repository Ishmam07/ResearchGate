# Phase 6.1 — PostgreSQL nullable search parameter fix

## Problem
The repository JPQL used `:query IS NULL OR LOWER(:query) ...`. With a null search value,
Hibernate/PostgreSQL could bind the parameter as `BYTEA`, causing `lower(bytea) does not exist`.

## Fix
- Normalize null/blank search terms to an empty String in `AdminUserDirectoryServiceImpl`.
- Remove the nullable-parameter branches from both researcher and administrator directory JPQL.
- An empty string produces `LIKE '%%'`, preserving the intended unfiltered directory behavior.

No database schema or production entity changes are included.

## Verification required
Run the targeted tests and then the full test suite on the local backend against `researchconnect_test`.
