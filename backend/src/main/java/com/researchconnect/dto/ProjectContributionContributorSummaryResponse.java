package com.researchconnect.dto;
import java.util.UUID;
public record ProjectContributionContributorSummaryResponse(UUID contributorUserId,String contributorUsername,long total,long submitted,long acknowledged,long rejected,long disputed) {}
