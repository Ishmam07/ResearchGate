-- Preserve one application per researcher and opportunity,
-- except when the owner has explicitly removed the accepted collaborator.
DROP INDEX uq_opportunity_applications_active_pair;

CREATE UNIQUE INDEX uq_opportunity_applications_active_pair
    ON opportunity_applications (opportunity_id, applicant_user_id)
    WHERE status <> 'REMOVED';
