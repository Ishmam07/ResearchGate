# Full-suite profile visibility test fixture fix

The profile service now checks account eligibility using the repository's locked lookup:
`findByIdAndAccountStatusForUpdate(userId, AccountStatus.ACTIVE)`.

The prior unit-test setup stubbed `findById(userId)`, which the service no longer calls. This caused valid ACTIVE scenarios to receive the mock's default empty result and caused unused-stubbing errors in SUSPENDED/DEACTIVATED scenarios.

The fixture now stubs the ACTIVE locked lookup only in the four scenarios expected to pass the account-status guard. SUSPENDED and DEACTIVATED scenarios deliberately leave the ACTIVE lookup unstubbed, so Mockito returns an empty result and the production guard rejects the update.

No production code or security behavior is changed.
