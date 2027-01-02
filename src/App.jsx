import PortfolioView from './PortfolioView.jsx';
import { LiveDashboard } from './LiveViews.jsx';
import LiveSearch, { openSearch } from './LiveSearch.jsx';
import { clearSearchCache } from './liveSearch.js';
import { findHelp } from './guideBrain.js';
import React, { useEffect, useLayoutEffect, useMemo, useRef, useState } from 'react';
import Skeleton from './Skeleton.jsx';
import NightLight from './NightLight.jsx';
import { flushSync } from 'react-dom';
import { getMockResearcherMatch, getMockOpportunityMatch } from './matching.js';
import { researchers as peopleSeed, seedOpportunities, seedProjects, seedRequests, seedActivities, seedMessages, seedFeedback, seedAdminReports, seedVerifications, seedAdminUsers, seedAudit, departments, topics as initialTopics } from './data.js';
import { clearCsrfToken, researchGateApi as api } from './api.js';
import { AdminAuditBackend, AdminCollaborationRequestAuditPage, AdminVerificationBackend, BackendDiscoveryPage, BackendResearcherDashboard, PrototypePageNotice, StudentAffiliationsPanel } from './BackendFeatures.jsx';
import BackendNotificationsPage from './BackendNotificationsPage.jsx';
import { getNotificationArrivalDecision } from './notification-arrival.js';
import AdminControlCenter from './AdminControlCenter.jsx';
import AdminAccountLifecyclePage from './AdminAccountLifecyclePage.jsx';
import AdminOpportunityModerationPage from './AdminOpportunityModerationPage.jsx';
import FeatureOrbit from './FeatureOrbit.jsx';
import ThreadHero from './ThreadHero.jsx';
import HeroMotion from './HeroMotion.jsx';
import Hero3D from './Hero3D.jsx';
import Manifesto3D from './Manifesto3D.jsx';
import { AnimatedNumber, AnimatedProgress } from './AnimatedMetric.jsx';

const ResearchProjectsPage = React.lazy(() => import('./ResearchProjectsPage.jsx'));
import { OpportunityCardView, fromMockOpportunity } from './OpportunityCards.jsx';
import './opportunity-cards.css';
import './saved-items.css';
const BackendOpportunitiesPage = React.lazy(() => import('./BackendOpportunitiesPage.jsx'));
const SavedItemsPage = React.lazy(() => import('./SavedItemsPage.jsx'));
const DirectMessagesView = React.lazy(() => import('./MessagesPage.jsx'));
const BackendRequestsPage = React.lazy(() => import('./BackendRequestsPage.jsx'));

const strings = {
  en: {
    brand:'Research Gate', uni:'DIU Research Collaboration Network', home:'Dashboard', discover:'Discover people', opportunities:'Opportunities', matches:'Smart matches', projects:'My projects', requests:'Requests & applications', messages:'Messages', feedback:'Reputation & feedback', portfolio:'Research portfolio', saved:'Saved', notifications:'Notifications', settings:'Settings',
    workspace:'WORKSPACE', yourSpace:'YOUR SPACE', administration:'ADMINISTRATION', overview:'Overview', verification:'Verification queue', reports:'Reports & appeals', users:'Manage users', reviewOpps:'Opportunity review', taxonomy:'Research taxonomy', audit:'Audit log',
    search:'Search researchers, topics, projects…', signIn:'Sign in', signup:'Create account', createAccount:'Create account', getStarted:'Get started', signOut:'Sign out', switchView:'Preview role', publicView:'Public view', studentView:'Student view', facultyView:'Faculty view', adminView:'Admin view', mock:'Prototype · mock data',
    dashboard:'Your research workspace', goodAfternoon:'Good afternoon', dashboardDesc:'Find your next collaborator, keep projects moving, and build a trusted research portfolio.',
    findCollaborator:'Find a collaborator', postOpportunity:'Post an opportunity', browseOpps:'Browse opportunities', viewAll:'View all', open:'Open', pending:'Pending', verified:'Verified', completed:'Completed',
    activeProjects:'Active projects', collaborators:'Collaborators', pendingRequests:'Pending requests', newMatches:'New matches', recommended:'Recommended for you', basedOn:'Based on your interests, skills and availability', researchOpps:'Research opportunities', recentActivity:'Recent activity', completeProfile:'Complete your researcher profile', profileTip:'Add a research goal and weekly availability to improve matching.', improveProfile:'Improve profile',
    filter:'Filters', departments:'Departments', allDepartments:'All departments', allRoles:'All roles', role:'Role', students:'Students', faculty:'Faculty', clearFilters:'Clear filters', results:'results', researchFit:'research fit', connect:'Connect', viewProfile:'View profile', save:'Save', savedLabel:'Saved', apply:'Apply to join', applied:'Applied', matchReasons:'Why this match', whyFit:'Why this fit?', hideExplanation:'Hide explanation', matchSignals:'Match signals', mockScoring:'Mock scoring explanation', topicRelevance:'Topic relevance', skillComplementarity:'Skills & complementarity', availabilityFit:'Availability fit', goalAlignment:'Goal alignment', mockOnlyNote:'Illustrative mock score only · not AI-generated or a measure of research ability.', fitNotRating:'Fit is not a rating of the person.', matchFormula:'Best fit combines topic relevance (35%), skills and complementarity (30%), availability (20%) and goal alignment (15%). Open “Why this fit?” on a card to inspect the mock signals. This is not a rating.',
    publicEyebrow:'A research community built around people', heroA:'Good research starts', heroB:'with the right people.', heroText:'Discover researchers across departments, find opportunities that fit your interests, and build teams that turn good questions into meaningful work.', browseResearchers:'Browse researchers', networkStats:'A more connected research community', howItWorks:'From research idea to research team', step1:'Describe your research', step1Text:'Share topics, methods, skills and how much time you can commit.', step2:'Find your people', step2Text:'Explore explainable matches and opportunities across departments.', step3:'Build something together', step3Text:'Agree on roles, record contributions and exchange fair feedback.', featured:'Featured opportunities', moreThanDirectory:'More than a directory', whyText:'A trusted place to discover collaborators, coordinate work and build evidence of your research contributions.',
    discoverTitle:'Discover researchers', discoverDesc:'Find people whose interests, skills and goals complement yours.', oppTitle:'Research opportunities', oppDesc:'Find a project to join or post an idea and recruit collaborators.', matchesTitle:'Your smartest next matches', matchesDesc:'Recommendations include clear reasons, not just an unexplained score.', matchPageEyebrow:'PERSONALIZED RESEARCH DISCOVERY', matchSummaryPeople:'Potential collaborators', matchSummaryOpps:'Relevant opportunities', matchSummarySignals:'Matching signals', matchSummaryNote:'Based on your research profile', matchJumpPeople:'People', matchJumpOpps:'Opportunities', matchJumpMethod:'How matching works', matchPlannerEyebrow:'IDEA-TO-TEAM PLANNER', matchPlannerTitle:'Turn a research idea into a team plan.', matchPlannerDesc:'Describe the question you want to explore. The demo will map the roles and skills a balanced team may need.', matchPlannerPrompt:'Your research idea', matchPlannerPlaceholder:'e.g. I want to evaluate a Bangla research-paper search system for grounded answers…', matchTryPrompt:'Try an example', matchTeamSize:'Ideal team size', matchSuggestTeam:'Suggest a team', matchPlannerStepsTitle:'From idea to team', matchPlannerStepOne:'Describe the research question', matchPlannerStepOneDesc:'Share the problem, domain and intended outcome.', matchPlannerStepTwo:'Map skills and roles', matchPlannerStepTwoDesc:'Identify the research, methods and engineering work involved.', matchPlannerStepThree:'Review the team plan', matchPlannerStepThreeDesc:'Use the role prompts to discover suitable collaborators.', matchPlannerPrivacy:'Mock suggestions only. Your idea stays in this local prototype.', matchTeamPlanTitle:'Suggested starting team', matchTeamPlanSubtitle:'A role blueprint for your idea', matchRoleLead:'Research lead', matchRoleLeadDesc:'Frame the question, define success criteria and coordinate the research direction.', matchRoleDomain:'Domain specialist', matchRoleDomainDesc:'Bring subject knowledge and validate whether the problem matters in context.', matchRoleMethods:'Data & methods', matchRoleMethodsDesc:'Prepare data, choose evaluation methods and document limitations.', matchRoleEngineering:'Engineering & tooling', matchRoleEngineeringDesc:'Build reproducible workflows, prototypes and technical infrastructure.', matchRoleWriting:'Analysis & communication', matchRoleWritingDesc:'Synthesize findings, document results and prepare clear research outputs.', matchTeamPlanNote:'These are role prompts, not a scientific assessment. Confirm methodology, ethics, feasibility and responsibilities with collaborators.', matchMethodEyebrow:'TRANSPARENT MATCHING', matchMethodTitle:'What makes a strong match?', matchMethodDesc:'Every recommendation combines four signals. Open “Why this fit?” on a result to inspect its individual evidence.', matchMethodTopic:'Research-topic relevance', matchMethodTopicDesc:'Shared and closely related research areas.', matchMethodSkills:'Skills & complementarity', matchMethodSkillsDesc:'Required skills plus expertise the team is missing.', matchMethodAvailability:'Availability fit', matchMethodAvailabilityDesc:'Whether weekly time commitments can overlap.', matchMethodGoals:'Goal alignment', matchMethodGoalsDesc:'Whether the person’s goals fit the project format.', matchMethodFormulaTitle:'How the mock score is weighted', matchMethodFormulaDesc:'Weights are fixed in this prototype and will later come from the matching service.', matchMethodDisclaimer:'A fit score describes compatibility with this specific opportunity—not a person’s overall ability, quality or worth.', matchPeopleTitle:'People who complement your interests', matchPeopleDesc:'Discover researchers with shared topics or skills that strengthen your team.', matchSearchPeople:'Search people, skills or topics…', matchAllRoles:'All roles', matchRoleStudents:'Students', matchRoleFaculty:'Faculty', matchSortBy:'Sort by', matchSortFit:'Best fit', matchSortActivity:'Most collaborative', matchSortName:'Name A–Z', matchShowing:'Showing', matchNoPeople:'No researcher matches these filters', matchNoPeopleDesc:'Try another keyword or select a different role.', matchClearFilters:'Clear filters', matchOppsTitle:'Opportunities that may fit', matchOppsDesc:'Research projects ranked against your interests, skills and available time.', matchSearchOpps:'Search opportunities, topics or skills…', matchOppsSortFit:'Best fit', matchOppsSortDeadline:'Deadline soon', matchOppsSortName:'Title A–Z', matchNoOpps:'No opportunities match this search', matchNoOppsDesc:'Try another topic or clear your search.', matchClearSearch:'Clear search', matchResultPeople:'researchers', matchResultOpps:'opportunities', projectsTitle:'My research projects', projectsDesc:'Create private research projects, manage their lifecycle, and track milestones.', requestsTitle:'Requests & applications', requestsDesc:'Review applications received on your Opportunities and track the applications you have submitted.', messagesTitle:'Messages', messagesDesc:'Keep project conversations and next steps easy to find.', feedbackTitle:'Reputation & feedback', feedbackDesc:'Build trust through verified collaboration—not open public voting.', portfolioTitle:'Your research portfolio', portfolioDesc:'Show your work, demonstrated skills and confirmed contributions.', savedTitle:'Your saved items', savedDesc:'Return to researchers and opportunities you want to revisit.', notificationsTitle:'Notifications', notificationsDesc:'Stay on top of requests, milestones and feedback windows.', settingsTitle:'Preferences & privacy', settingsDesc:'Control your experience, profile visibility and notifications.',
    createProject:'Create project', showDetails:'Show details', progress:'Progress', members:'members', availability:'Availability', interests:'Research interests', skills:'Skills', experience:'Experience', collabHistory:'Verified collaborations', sendRequest:'Send request', cancel:'Cancel', close:'Close', saveChanges:'Save changes', messagePlaceholder:'Write a message…', send:'Send', incoming:'Incoming', outgoing:'Sent by you', accept:'Accept', decline:'Decline', withdraw:'Withdraw', requestSent:'Request sent',
    feedbackToDo:'Feedback to complete', leaveFeedback:'Leave feedback', submitted:'Submitted', adminTitle:'Community operations', adminDesc:'Support trust, safety and accurate research identities across the network.', totalMembers:'Total members', liveOpps:'Live opportunities', reviewsNeeded:'Reviews needed', activeReports:'Active reports', reviewNow:'Review now', approve:'Approve', reject:'Reject', resolve:'Resolve', dismiss:'Dismiss', restrict:'Restrict account', restore:'Restore access', status:'Status', reason:'Reason', target:'Target', action:'Action', actor:'Actor', time:'Time', priority:'Priority', searchUsers:'Search by name, email or department…',
    noResults:'No results found', tryAgain:'Try a different search or clear the filters.', success:'Your action has been recorded in this prototype.', mockNotice:'Local prototype only: no email, API or database is connected.', email:'University email', password:'Password', fullName:'Full name', confirmPassword:'Confirm password', remember:'Remember me', forgot:'Forgot password?', newTo:'New to Research Gate?', already:'Already have an account?', signUp:'Sign up', loginTitle:'Welcome back', loginSub:'Continue building meaningful research connections.', signupTitle:'Build your research profile', signupSub:'Join a university community that makes collaboration easier.', joinAs:'I am joining as', studentRole:'Student researcher', facultyRole:'Faculty researcher', agree:'I agree to the community guidelines and privacy policy.', verifyNote:'University affiliation verification is required for a trusted research network.', demoEnter:'Enter demo workspace', passwordHint:'At least 8 characters', invalidLogin:'Enter a university email and a password with at least 8 characters.', invalidSignup:'Complete the required fields and use matching passwords.',
    createOpportunityTitle:'Post a research opportunity', title:'Opportunity title', description:'Project overview', topic:'Research area', requiredSkills:'Skills needed', commitment:'Weekly commitment', duration:'Project duration', openings:'Open roles', deadline:'Application deadline', publish:'Publish opportunity', opportunityHint:'Keep the scope, required skills and expected time commitment clear.', projectTitle:'Project title', projectGoal:'Goal and description', projectSkillHint:'Separate skills with commas.', searchLabel:'Search', relevance:'Most relevant', newest:'Newest', all:'All', visibility:'Profile visibility', campusOnly:'Verified university members', publicProfile:'Public profile', privateProfile:'Private', emailAlerts:'Email alerts', matchAlerts:'New match alerts', projectReminders:'Project reminders', appearance:'Appearance', language:'Language', privacy:'Privacy & safety', profileSettings:'Profile settings', preferencesSaved:'Preferences saved',
  },
  bn: {
    brand:'রিসার্চকানেক্ট', uni:'ডিআইইউ রিসার্চ নেটওয়ার্ক', home:'ড্যাশবোর্ড', discover:'গবেষক খুঁজুন', opportunities:'গবেষণার সুযোগ', matches:'স্মার্ট ম্যাচ', projects:'আমার প্রজেক্ট', requests:'অনুরোধ ও আবেদন', messages:'বার্তা', feedback:'রেপুটেশন ও মতামত', portfolio:'গবেষণা পোর্টফোলিও', saved:'সংরক্ষিত', notifications:'নোটিফিকেশন', settings:'সেটিংস', workspace:'কাজের ক্ষেত্র', yourSpace:'আপনার স্পেস', administration:'অ্যাডমিন', overview:'ওভারভিউ', verification:'ভেরিফিকেশন কিউ', reports:'রিপোর্ট ও আপিল', users:'ইউজার ম্যানেজমেন্ট', reviewOpps:'সুযোগ পর্যালোচনা', taxonomy:'রিসার্চ ট্যাক্সোনমি', audit:'অডিট লগ',
    search:'গবেষক, বিষয় বা প্রজেক্ট খুঁজুন…', signIn:'লগইন', signup:'অ্যাকাউন্ট খুলুন', createAccount:'অ্যাকাউন্ট তৈরি করুন', getStarted:'শুরু করুন', signOut:'লগআউট', switchView:'ভিউ বদলান', publicView:'পাবলিক ভিউ', studentView:'শিক্ষার্থী ভিউ', facultyView:'শিক্ষক ভিউ', adminView:'অ্যাডমিন ভিউ', mock:'প্রোটোটাইপ · নমুনা ডেটা', dashboard:'আপনার গবেষণা কর্মক্ষেত্র', goodAfternoon:'শুভ অপরাহ্ণ', dashboardDesc:'সহযোগী খুঁজুন, প্রজেক্ট এগিয়ে নিন এবং বিশ্বাসযোগ্য গবেষণা পোর্টফোলিও তৈরি করুন।', findCollaborator:'সহযোগী খুঁজুন', postOpportunity:'সুযোগ পোস্ট করুন', browseOpps:'সুযোগ দেখুন', viewAll:'সব দেখুন', open:'খোলা', pending:'অপেক্ষমাণ', verified:'যাচাইকৃত', completed:'সম্পন্ন', activeProjects:'চলমান প্রজেক্ট', collaborators:'সহযোগী', pendingRequests:'অপেক্ষমাণ অনুরোধ', newMatches:'নতুন ম্যাচ', recommended:'আপনার জন্য প্রস্তাবিত', basedOn:'আপনার আগ্রহ, দক্ষতা ও সময়ের ভিত্তিতে', researchOpps:'গবেষণার সুযোগ', recentActivity:'সাম্প্রতিক কার্যক্রম', completeProfile:'গবেষক প্রোফাইল সম্পূর্ণ করুন', profileTip:'ম্যাচিং উন্নত করতে গবেষণার লক্ষ্য ও সাপ্তাহিক সময় যোগ করুন।', improveProfile:'প্রোফাইল উন্নত করুন',
    filter:'ফিল্টার', departments:'বিভাগ', allDepartments:'সব বিভাগ', allRoles:'সব ধরনের গবেষক', role:'ভূমিকা', students:'শিক্ষার্থী', faculty:'শিক্ষক', clearFilters:'ফিল্টার মুছুন', results:'টি ফলাফল', researchFit:'ম্যাচ', connect:'যোগাযোগ', viewProfile:'প্রোফাইল দেখুন', save:'সংরক্ষণ', savedLabel:'সংরক্ষিত', apply:'যোগদানের আবেদন', applied:'আবেদন করা হয়েছে', matchReasons:'ম্যাচের কারণ', whyFit:'কেন এই ম্যাচ?', hideExplanation:'ব্যাখ্যা বন্ধ করুন', matchSignals:'মিলের সংকেত', mockScoring:'নমুনা স্কোরের ব্যাখ্যা', topicRelevance:'গবেষণার বিষয়ের মিল', skillComplementarity:'দক্ষতা ও পরিপূরকতা', availabilityFit:'সময় দেওয়ার সামঞ্জস্য', goalAlignment:'গবেষণার লক্ষ্যের মিল', mockOnlyNote:'শুধু নমুনা স্কোর · AI দিয়ে তৈরি নয় এবং গবেষণার সক্ষমতার পরিমাপও নয়।', fitNotRating:'ম্যাচ স্কোর ব্যক্তির রেটিং নয়।', matchFormula:'Best fit হিসাব করা হয়েছে গবেষণার বিষয়ের মিল (৩৫%), দক্ষতা ও পরিপূরকতা (৩০%), সময় দেওয়ার সামঞ্জস্য (২০%) এবং লক্ষ্যের মিল (১৫%) দিয়ে। নমুনা সংকেত দেখতে কার্ডের “কেন এই ম্যাচ?” খুলুন। এটি কোনো রেটিং নয়।', publicEyebrow:'মানুষকে কেন্দ্র করে গবেষক কমিউনিটি', heroA:'ভালো গবেষণা শুরু হয়', heroB:'সঠিক মানুষদের নিয়ে।', heroText:'বিভিন্ন বিভাগের গবেষক খুঁজুন, নিজের আগ্রহের সুযোগ আবিষ্কার করুন এবং ভালো প্রশ্নকে অর্থবহ কাজে রূপ দিতে টিম গড়ুন।', browseResearchers:'গবেষক দেখুন', networkStats:'আরও সংযুক্ত গবেষণা কমিউনিটি', howItWorks:'গবেষণার ধারণা থেকে টিম', step1:'গবেষণার কথা বলুন', step1Text:'বিষয়, পদ্ধতি, দক্ষতা ও সময়ের তথ্য দিন।', step2:'সঠিক মানুষ খুঁজুন', step2Text:'ব্যাখ্যাসহ ম্যাচ ও অন্য বিভাগের সুযোগ দেখুন।', step3:'একসঙ্গে কাজ করুন', step3Text:'দায়িত্ব ঠিক করুন, অবদান নথিভুক্ত করুন ও ন্যায্য মতামত দিন।', featured:'নির্বাচিত সুযোগ', moreThanDirectory:'শুধু একটি ডিরেক্টরি নয়', whyText:'সহযোগী খোঁজা, কাজ পরিচালনা এবং গবেষণার অবদানের প্রমাণ গড়ার একটি বিশ্বাসযোগ্য জায়গা।',
    discoverTitle:'গবেষক আবিষ্কার করুন', discoverDesc:'যাদের আগ্রহ, দক্ষতা ও লক্ষ্য আপনার সঙ্গে মেলে, তাদের খুঁজুন।', oppTitle:'গবেষণার সুযোগ', oppDesc:'কোনো প্রজেক্টে যোগ দিন অথবা ধারণা পোস্ট করে সহযোগী নিন।', matchesTitle:'আপনার জন্য সেরা ম্যাচ', matchesDesc:'প্রতিটি সুপারিশে মিলের কারণ দেখানো হবে, শুধু একটি স্কোর নয়।', matchPageEyebrow:'আপনার জন্য গবেষক আবিষ্কার', matchSummaryPeople:'সম্ভাব্য সহযোগী', matchSummaryOpps:'প্রাসঙ্গিক সুযোগ', matchSummarySignals:'ম্যাচিং সংকেত', matchSummaryNote:'আপনার গবেষণা প্রোফাইলের ভিত্তিতে', matchJumpPeople:'গবেষক', matchJumpOpps:'সুযোগ', matchJumpMethod:'ম্যাচিং পদ্ধতি', matchPlannerEyebrow:'গবেষণার ধারণা থেকে টিম', matchPlannerTitle:'গবেষণার ধারণাকে টিম পরিকল্পনায় রূপ দিন।', matchPlannerDesc:'আপনি যে গবেষণা প্রশ্নটি নিয়ে কাজ করতে চান তা লিখুন। নমুনা সিস্টেমটি দেখাবে একটি ভারসাম্যপূর্ণ টিমে কী ধরনের ভূমিকা ও দক্ষতা প্রয়োজন হতে পারে।', matchPlannerPrompt:'আপনার গবেষণার ধারণা', matchPlannerPlaceholder:'যেমন: নির্ভরযোগ্য উত্তরসহ বাংলা গবেষণাপত্র খোঁজার সিস্টেম মূল্যায়ন করতে চাই…', matchTryPrompt:'উদাহরণ চেষ্টা করুন', matchTeamSize:'আদর্শ টিমের আকার', matchSuggestTeam:'টিম সাজেস্ট করুন', matchPlannerStepsTitle:'ধারণা থেকে টিম', matchPlannerStepOne:'গবেষণা প্রশ্ন লিখুন', matchPlannerStepOneDesc:'সমস্যা, ক্ষেত্র ও প্রত্যাশিত ফলাফল জানান।', matchPlannerStepTwo:'দক্ষতা ও ভূমিকা নির্ধারণ', matchPlannerStepTwoDesc:'গবেষণা, পদ্ধতি ও ইঞ্জিনিয়ারিংয়ের কাজগুলো চিহ্নিত করুন।', matchPlannerStepThree:'টিম পরিকল্পনা পর্যালোচনা', matchPlannerStepThreeDesc:'উপযুক্ত সহযোগী খুঁজতে ভূমিকার প্রস্তাবগুলো ব্যবহার করুন।', matchPlannerPrivacy:'এগুলো নমুনা পরামর্শ। আপনার ধারণা এই লোকাল প্রোটোটাইপেই থাকে।', matchTeamPlanTitle:'প্রস্তাবিত প্রাথমিক টিম', matchTeamPlanSubtitle:'আপনার ধারণার জন্য সম্ভাব্য ভূমিকার কাঠামো', matchRoleLead:'গবেষণা সমন্বয়ক', matchRoleLeadDesc:'প্রশ্ন নির্ধারণ, সাফল্যের মানদণ্ড তৈরি এবং গবেষণার দিক সমন্বয় করবেন।', matchRoleDomain:'বিষয়ভিত্তিক বিশেষজ্ঞ', matchRoleDomainDesc:'বিষয়জ্ঞান দেবেন এবং বাস্তব প্রেক্ষাপটে সমস্যাটির গুরুত্ব যাচাই করবেন।', matchRoleMethods:'ডেটা ও গবেষণা পদ্ধতি', matchRoleMethodsDesc:'ডেটা প্রস্তুত, মূল্যায়ন পদ্ধতি নির্বাচন এবং সীমাবদ্ধতা নথিভুক্ত করবেন।', matchRoleEngineering:'ইঞ্জিনিয়ারিং ও টুলিং', matchRoleEngineeringDesc:'পুনরুৎপাদনযোগ্য workflow, prototype ও প্রযুক্তিগত অবকাঠামো তৈরি করবেন।', matchRoleWriting:'বিশ্লেষণ ও যোগাযোগ', matchRoleWritingDesc:'ফলাফল একত্র করবেন, নথি তৈরি করবেন এবং গবেষণার ফল পরিষ্কারভাবে উপস্থাপন করবেন।', matchTeamPlanNote:'এগুলো সম্ভাব্য ভূমিকার পরামর্শ, বৈজ্ঞানিক মূল্যায়ন নয়। পদ্ধতি, নৈতিকতা, বাস্তবতা ও দায়িত্ব সহযোগীদের সঙ্গে নিশ্চিত করুন।', matchMethodEyebrow:'স্বচ্ছ ম্যাচিং পদ্ধতি', matchMethodTitle:'কোন বিষয়গুলো ভালো ম্যাচ তৈরি করে?', matchMethodDesc:'প্রতিটি সুপারিশ চারটি সংকেতের সমন্বয়ে তৈরি। প্রতিটি ফলাফলে “কেন এই ম্যাচ?” খুলে বিস্তারিত প্রমাণ দেখুন।', matchMethodTopic:'গবেষণার বিষয়ের মিল', matchMethodTopicDesc:'একই বা কাছাকাছি গবেষণার ক্ষেত্র।', matchMethodSkills:'দক্ষতা ও পরিপূরকতা', matchMethodSkillsDesc:'প্রয়োজনীয় দক্ষতা এবং টিমে যে বিশেষজ্ঞতার ঘাটতি আছে।', matchMethodAvailability:'সময় দেওয়ার সামঞ্জস্য', matchMethodAvailabilityDesc:'সাপ্তাহিক সময়ের প্রতিশ্রুতি একে অন্যের সঙ্গে মেলে কি না।', matchMethodGoals:'লক্ষ্যের সামঞ্জস্য', matchMethodGoalsDesc:'ব্যক্তির লক্ষ্য প্রজেক্টের ধরন ও উদ্দেশ্যের সঙ্গে মেলে কি না।', matchMethodFormulaTitle:'নমুনা স্কোরের ওজন', matchMethodFormulaDesc:'এই প্রোটোটাইপে ওজনগুলো নির্দিষ্ট; পরে matching service থেকে আসবে।', matchMethodDisclaimer:'ম্যাচ স্কোর একটি নির্দিষ্ট সুযোগের সঙ্গে সামঞ্জস্য বোঝায়—ব্যক্তির সামগ্রিক দক্ষতা, মান বা মূল্য নয়।', matchPeopleTitle:'আপনার আগ্রহের পরিপূরক গবেষক', matchPeopleDesc:'একই গবেষণার বিষয় বা আপনার টিমকে শক্তিশালী করতে পারে এমন দক্ষতার গবেষক খুঁজুন।', matchSearchPeople:'নাম, দক্ষতা বা বিষয় দিয়ে খুঁজুন…', matchAllRoles:'সব ভূমিকা', matchRoleStudents:'শিক্ষার্থী', matchRoleFaculty:'শিক্ষক', matchSortBy:'সাজান', matchSortFit:'সেরা ম্যাচ', matchSortActivity:'বেশি সহযোগিতার অভিজ্ঞতা', matchSortName:'নাম A–Z', matchShowing:'দেখানো হচ্ছে', matchNoPeople:'এই ফিল্টারে কোনো গবেষক পাওয়া যায়নি', matchNoPeopleDesc:'অন্য keyword ব্যবহার করুন অথবা ভূমিকা পরিবর্তন করুন।', matchClearFilters:'ফিল্টার মুছুন', matchOppsTitle:'আপনার জন্য উপযোগী গবেষণার সুযোগ', matchOppsDesc:'আপনার আগ্রহ, দক্ষতা ও সময়ের সঙ্গে মিলিয়ে সাজানো গবেষণা প্রজেক্ট।', matchSearchOpps:'সুযোগ, বিষয় বা দক্ষতা দিয়ে খুঁজুন…', matchOppsSortFit:'সেরা ম্যাচ', matchOppsSortDeadline:'যার deadline আগে', matchOppsSortName:'শিরোনাম A–Z', matchNoOpps:'এই অনুসন্ধানে কোনো সুযোগ পাওয়া যায়নি', matchNoOppsDesc:'অন্য বিষয় দিয়ে খুঁজুন অথবা অনুসন্ধান মুছে দিন।', matchClearSearch:'অনুসন্ধান মুছুন', matchResultPeople:'জন গবেষক', matchResultOpps:'টি সুযোগ', projectsTitle:'আমার গবেষণা প্রজেক্ট', projectsDesc:'নিজের private research project তৈরি করুন, lifecycle পরিচালনা করুন এবং milestone track করুন।', requestsTitle:'অনুরোধ ও আবেদন', requestsDesc:'আপনার Opportunity-তে আসা আবেদন পর্যালোচনা করুন এবং নিজের জমা দেওয়া আবেদন track করুন।', messagesTitle:'বার্তা', messagesDesc:'প্রজেক্টের কথোপকথন ও পরবর্তী পদক্ষেপ সহজে খুঁজুন।', feedbackTitle:'রেপুটেশন ও মতামত', feedbackDesc:'উন্মুক্ত ভোটের বদলে যাচাইকৃত সহযোগিতার মাধ্যমে বিশ্বাস গড়ুন।', portfolioTitle:'আপনার গবেষণা পোর্টফোলিও', portfolioDesc:'কাজ, প্রদর্শিত দক্ষতা ও নিশ্চিত অবদান দেখান।', savedTitle:'সংরক্ষিত আইটেম', savedDesc:'পরে দেখার জন্য রাখা গবেষক ও সুযোগে ফিরে যান।', notificationsTitle:'নোটিফিকেশন', notificationsDesc:'অনুরোধ, মাইলস্টোন ও মতামতের সময়সীমা জানুন।', settingsTitle:'পছন্দ ও গোপনীয়তা', settingsDesc:'আপনার অভিজ্ঞতা, প্রোফাইল দৃশ্যমানতা ও নোটিফিকেশন নিয়ন্ত্রণ করুন।',
    createProject:'প্রজেক্ট তৈরি', showDetails:'বিস্তারিত দেখুন', progress:'অগ্রগতি', members:'জন সদস্য', availability:'সময় দিতে পারবেন', interests:'গবেষণার আগ্রহ', skills:'দক্ষতা', experience:'অভিজ্ঞতা', collabHistory:'যাচাইকৃত সহযোগিতা', sendRequest:'অনুরোধ পাঠান', cancel:'বাতিল', close:'বন্ধ', saveChanges:'পরিবর্তন সংরক্ষণ', messagePlaceholder:'বার্তা লিখুন…', send:'পাঠান', incoming:'আগত', outgoing:'আপনার পাঠানো', accept:'গ্রহণ', decline:'প্রত্যাখ্যান', withdraw:'প্রত্যাহার', requestSent:'অনুরোধ পাঠানো হয়েছে', feedbackToDo:'যে মতামত বাকি', leaveFeedback:'মতামত দিন', submitted:'জমা হয়েছে', adminTitle:'কমিউনিটি পরিচালনা', adminDesc:'নেটওয়ার্কে বিশ্বাস, নিরাপত্তা ও সঠিক গবেষক পরিচয় নিশ্চিত করুন।', totalMembers:'মোট সদস্য', liveOpps:'চলমান সুযোগ', reviewsNeeded:'পর্যালোচনা বাকি', activeReports:'সক্রিয় রিপোর্ট', reviewNow:'পর্যালোচনা করুন', approve:'অনুমোদন', reject:'প্রত্যাখ্যান', resolve:'সমাধান', dismiss:'খারিজ', restrict:'অ্যাকাউন্ট সীমিত', restore:'অ্যাক্সেস ফিরিয়ে দিন', status:'অবস্থা', reason:'কারণ', target:'লক্ষ্য', action:'অ্যাকশন', actor:'কর্তা', time:'সময়', priority:'অগ্রাধিকার', searchUsers:'নাম, ইমেইল বা বিভাগ দিয়ে খুঁজুন…', noResults:'কোনো ফলাফল নেই', tryAgain:'অন্য শব্দ দিয়ে খুঁজুন অথবা ফিল্টার মুছুন।', success:'এই প্রোটোটাইপে আপনার কাজটি রেকর্ড করা হয়েছে।', mockNotice:'শুধু প্রোটোটাইপ: কোনো ইমেইল, API বা ডাটাবেস সংযুক্ত নেই।', email:'বিশ্ববিদ্যালয়ের ইমেইল', password:'পাসওয়ার্ড', fullName:'পূর্ণ নাম', confirmPassword:'পাসওয়ার্ড নিশ্চিত করুন', remember:'মনে রাখুন', forgot:'পাসওয়ার্ড ভুলে গেছেন?', newTo:'নতুন ব্যবহারকারী?', already:'আগে থেকেই অ্যাকাউন্ট আছে?', signUp:'নিবন্ধন', loginTitle:'আবার স্বাগতম', loginSub:'অর্থবহ গবেষণা সহযোগিতা এগিয়ে নিন।', signupTitle:'গবেষক প্রোফাইল তৈরি করুন', signupSub:'সহযোগিতাকে সহজ করে এমন বিশ্ববিদ্যালয় কমিউনিটিতে যোগ দিন।', joinAs:'আপনি কোন পরিচয়ে যোগ দিচ্ছেন?', studentRole:'শিক্ষার্থী গবেষক', facultyRole:'শিক্ষক গবেষক', agree:'কমিউনিটি নির্দেশিকা ও গোপনীয়তা নীতিতে সম্মত।', verifyNote:'বিশ্বাসযোগ্য নেটওয়ার্কের জন্য বিশ্ববিদ্যালয়ের পরিচয় যাচাই প্রয়োজন।', demoEnter:'ডেমো ওয়ার্কস্পেসে প্রবেশ', passwordHint:'কমপক্ষে ৮ অক্ষর', invalidLogin:'বিশ্ববিদ্যালয়ের ইমেইল ও কমপক্ষে ৮ অক্ষরের পাসওয়ার্ড দিন।', invalidSignup:'প্রয়োজনীয় তথ্য পূরণ করুন এবং একই পাসওয়ার্ড দিন।',
    createOpportunityTitle:'গবেষণার সুযোগ পোস্ট করুন', title:'সুযোগের শিরোনাম', description:'প্রজেক্টের বিবরণ', topic:'গবেষণার ক্ষেত্র', requiredSkills:'প্রয়োজনীয় দক্ষতা', commitment:'সাপ্তাহিক সময়', duration:'প্রজেক্টের সময়কাল', openings:'খালি ভূমিকা', deadline:'আবেদনের শেষ সময়', publish:'সুযোগ প্রকাশ করুন', opportunityHint:'কাজের পরিধি, দক্ষতা ও প্রত্যাশিত সময় স্পষ্টভাবে লিখুন।', projectTitle:'প্রজেক্টের নাম', projectGoal:'লক্ষ্য ও বিবরণ', projectSkillHint:'কমা দিয়ে আলাদা দক্ষতা লিখুন।', searchLabel:'খুঁজুন', relevance:'সর্বাধিক প্রাসঙ্গিক', newest:'নতুন', all:'সব', visibility:'প্রোফাইল দৃশ্যমানতা', campusOnly:'যাচাইকৃত বিশ্ববিদ্যালয় সদস্য', publicProfile:'পাবলিক প্রোফাইল', privateProfile:'ব্যক্তিগত', emailAlerts:'ইমেইল নোটিফিকেশন', matchAlerts:'নতুন ম্যাচ অ্যালার্ট', projectReminders:'প্রজেক্ট রিমাইন্ডার', appearance:'দেখানোর ধরন', language:'ভাষা', privacy:'গোপনীয়তা ও নিরাপত্তা', profileSettings:'প্রোফাইল সেটিংস', preferencesSaved:'পছন্দ সংরক্ষিত হয়েছে',
  }
 };

const guideContent = {
  en: {
    public: [
      {page:'home', icon:'home', title:'Welcome to Research Gate', description:'This is the public entry point. Learn how the university research network connects students, faculty and project opportunities.', tip:'Start here to understand the platform.'},
      {page:'discover', icon:'search', title:'Discover researchers', description:'Search across departments by research interests, skills and roles. Open a profile to understand someone’s work before sending a request.', tip:'Try a topic such as medical AI or computer vision.'},
      {page:'opportunities', icon:'book', title:'Explore opportunities', description:'Browse faculty-led and student-led research projects. Sign in to apply, save opportunities or create your own.', tip:'Choose a project that fits your skills and time.'}
    ],
    student: [
      {page:'dashboard', icon:'home', title:'Your research workspace', description:'Your dashboard brings together active projects, new matches, pending requests and useful next steps.', tip:'Use the quick actions to get started.'},
      {page:'discover', icon:'search', title:'Find the right people', description:'Search students and faculty across departments. Filter by research topic, skills and role, then open a profile to review the details.', tip:'Save researchers you may want to contact later.'},
      {page:'matches', icon:'sparkles', title:'Understand your best matches', description:'Smart Matches explains why a person or opportunity may fit your goals. The score is a project-specific compatibility signal, not a rating of someone’s ability.', tip:'Open “Why this fit?” to inspect each matching factor.'},
      {page:'opportunities', icon:'book', title:'Join or post an opportunity', description:'Apply to an open research opportunity or create a student-led project and invite another student with complementary skills.', tip:'Be clear about tasks, time commitment and expected outcomes.'},
      {page:'projects', icon:'folder', title:'Manage research projects', description:'Create your own private research project, update its lifecycle and organize milestones. Team membership and contribution records are introduced in a later phase.', tip:'Start with a clear research goal, stage and realistic timeline.'},
      {page:'requests', icon:'users', title:'Review requests & applications', description:'Track the applications you have submitted and review applications received on your own Opportunities. Direct team invitations will be introduced separately in Phase 8.', tip:'Review the applicant statement and Opportunity context before making a decision.'},
      {page:'messages', icon:'message', title:'Keep conversations together', description:'Use project-related messages to clarify next steps and keep collaboration communication easy to find.', tip:'Avoid sharing confidential data in public messages.'},
      {page:'feedback', icon:'star', title:'Build a fair reputation', description:'After verified collaboration, exchange structured feedback about contribution, reliability, teamwork and communication.', tip:'Feedback is tied to real project participation—not open public voting.'},
      {page:'portfolio', icon:'file', title:'Show your research work', description:'Your portfolio can present completed projects, demonstrated skills and collaborator-confirmed contributions—even before your first publication.', tip:'Add evidence links and keep claims accurate.'},
      {page:'saved', icon:'bookmark', title:'Return to saved research', description:'Keep promising researchers and opportunities in one personal shortlist so you can revisit them when you are ready.', tip:'Save from a profile or opportunity card.'},
      {page:'notifications', icon:'bell', title:'Stay up to date', description:'See new collaboration requests, project milestones, match alerts and feedback windows in one place.', tip:'Tune the notification types in Settings.'},
      {page:'settings', icon:'settings', title:'Set your preferences and privacy', description:'Choose your language, theme, profile visibility and notification preferences. Private project information stays protected by default.', tip:'You can restart this guide any time from the floating assistant.'}
    ],
    faculty: [
      {page:'dashboard', icon:'home', title:'Your faculty workspace', description:'See current projects, collaboration requests, relevant researchers and key activity from one place.', tip:'Use the main actions to recruit or discover collaborators.'},
      {page:'opportunities', icon:'book', title:'Publish a research opportunity', description:'Describe the research question, project stage, required skills, openings, commitment and expected deliverables.', tip:'Specific requirements make applications more relevant.'},
      {page:'discover', icon:'search', title:'Discover students and peers', description:'Find potential student collaborators or faculty peers across departments using topics, skills and research methods.', tip:'Review profile evidence and availability, not only titles.'},
      {page:'matches', icon:'sparkles', title:'Review explainable matches', description:'Explore people and opportunities ranked against a particular research goal. Open the explanation to inspect topic, skills, availability and goal alignment.', tip:'Treat match scores as guidance, not academic evaluation.'},
      {page:'projects', icon:'folder', title:'Coordinate research projects', description:'Create private research projects, manage lifecycle transitions and keep milestones organized. Team membership and contribution records are part of a later phase.', tip:'Define a clear goal and update milestones as the work progresses.'},
      {page:'requests', icon:'users', title:'Review received applications', description:'See applications across your own Opportunities, review each applicant statement and record an accept, reject or under-review decision.', tip:'Accepting an application does not create Project membership; use the explicit team workflow when Phase 8 is available.'},
      {page:'messages', icon:'message', title:'Communicate with collaborators', description:'Keep project discussions and next steps accessible to the approved project members.', tip:'Use clear, respectful communication and agreed channels.'},
      {page:'feedback', icon:'star', title:'Exchange structured feedback', description:'Provide feedback after verified collaboration using contribution, reliability, communication and teamwork criteria.', tip:'Feedback should be fair, contextual and evidence-aware.'},
      {page:'portfolio', icon:'file', title:'Review research contributions', description:'Use the portfolio to understand a researcher’s completed work, demonstrated skills and confirmed contributions.', tip:'Do not treat publication count as the only evidence of potential.'},
      {page:'saved', icon:'bookmark', title:'Keep a shortlist', description:'Save interesting researchers and opportunities so you can return to them when planning a collaboration.', tip:'Use saved items to organize possible next steps.'},
      {page:'notifications', icon:'bell', title:'Track important updates', description:'Review new requests, project milestones and feedback windows from your notification center.', tip:'Set the alerts you need in Settings.'},
      {page:'settings', icon:'settings', title:'Manage preferences and privacy', description:'Configure language, theme, visibility and notifications. Protect unpublished research and private project content.', tip:'Restart this faculty guide from the floating assistant whenever needed.'}
    ],
    admin: [
      {page:'admin-overview', icon:'home', title:'Institutional overview', description:'See the live pending affiliation-verification queue and your authenticated Admin workspace.', tip:'Review only records returned by the protected backend queue.'},
      {page:'admin-verification', icon:'shield', title:'Verify university affiliation', description:'Review the private ID-card evidence, inspect the case audit and record an approve/reject decision with a reason.', tip:'Email OTP proves mailbox access; the ID card supports the affiliation review.'},
      {page:'admin-audit', icon:'clipboard', title:'Review affiliation audit history', description:'Inspect audit events for verification cases loaded from the queue in this session.', tip:'This is the separate affiliation verification audit, not collaboration request history.'},
      {page:'admin-collaboration-audit', icon:'clipboard', title:'Review collaboration request audit history', description:'Search immutable history for Opportunity Applications, Opportunity Invitations and Project Invitations. Filter by request, actor or time range.', tip:'This read-only Admin view never edits or deletes audit events.'},
      {page:'admin-opportunities', icon:'book', title:'Moderate research opportunities', description:'Search opportunities, hide or restore public visibility, and record a reasoned soft-removal with immutable audit history.', tip:'Moderation never hard-deletes opportunities or their collaboration history.'},
      {page:'settings', icon:'settings', title:'Set your workspace preferences', description:'Choose the interface language, theme and local display preferences.', tip:'Researcher profile visibility does not apply to Admin accounts.'}
    ]
  },
  bn: {
    public: [
      {page:'home', icon:'home', title:'Research Gate-এ স্বাগতম', description:'এটি প্ল্যাটফর্মের মূল প্রবেশদ্বার। কীভাবে শিক্ষার্থী, শিক্ষক ও গবেষণা প্রকল্পগুলো এক নেটওয়ার্কে যুক্ত হয় তা এখানে বুঝতে পারবেন।', tip:'প্ল্যাটফর্ম সম্পর্কে জানতে এখান থেকে শুরু করুন।'},
      {page:'discover', icon:'search', title:'গবেষক খুঁজুন', description:'বিভাগ, গবেষণার আগ্রহ, দক্ষতা ও ভূমিকা অনুযায়ী শিক্ষার্থী এবং শিক্ষক খুঁজুন। যোগাযোগের আগে প্রোফাইল দেখে নিন।', tip:'Medical AI বা Computer Vision-এর মতো বিষয় দিয়ে খুঁজে দেখুন।'},
      {page:'opportunities', icon:'book', title:'গবেষণার সুযোগ দেখুন', description:'শিক্ষক ও শিক্ষার্থীদের পোস্ট করা গবেষণা প্রকল্প দেখুন। আবেদন, সেভ বা নিজের প্রকল্প তৈরি করতে লগইন করুন।', tip:'নিজের দক্ষতা ও সময়ের সঙ্গে মেলে এমন প্রকল্প বেছে নিন।'}
    ],
    student: [
      {page:'dashboard', icon:'home', title:'আপনার গবেষণা কর্মক্ষেত্র', description:'ড্যাশবোর্ডে চলমান প্রজেক্ট, নতুন ম্যাচ, অপেক্ষমাণ অনুরোধ এবং পরবর্তী কাজগুলো একসঙ্গে পাবেন।', tip:'শুরু করতে quick action ব্যবহার করুন।'},
      {page:'discover', icon:'search', title:'উপযুক্ত গবেষক খুঁজুন', description:'বিভাগ, গবেষণার বিষয়, দক্ষতা ও ভূমিকা অনুযায়ী শিক্ষার্থী এবং শিক্ষক খুঁজুন। প্রোফাইল খুলে বিস্তারিত দেখুন।', tip:'পরে যোগাযোগ করার জন্য পছন্দের গবেষক সেভ করুন।'},
      {page:'matches', icon:'sparkles', title:'কেন এই ম্যাচ ভালো বুঝুন', description:'Smart Matches জানায় কেন কোনো ব্যক্তি বা সুযোগ আপনার লক্ষ্যের সঙ্গে মানানসই হতে পারে। স্কোরটি নির্দিষ্ট প্রজেক্টের সামঞ্জস্য—কারও যোগ্যতার রেটিং নয়।', tip:'প্রতিটি কারণ দেখতে “Why this fit?” খুলুন।'},
      {page:'opportunities', icon:'book', title:'প্রজেক্টে যোগ দিন বা পোস্ট করুন', description:'গবেষণার সুযোগে আবেদন করুন, অথবা নিজে student-led project তৈরি করে complementary skill থাকা অন্য শিক্ষার্থীকে আমন্ত্রণ জানান।', tip:'কাজ, সময় ও প্রত্যাশিত ফলাফল পরিষ্কার রাখুন।'},
      {page:'projects', icon:'folder', title:'গবেষণা প্রজেক্ট পরিচালনা করুন', description:'নিজের private research project তৈরি করুন, lifecycle update করুন এবং milestone সাজিয়ে রাখুন। Team membership ও contribution পরবর্তী phase-এ আসবে।', tip:'পরিষ্কার গবেষণা লক্ষ্য, ধাপ এবং বাস্তবসম্মত সময়সীমা নির্ধারণ করুন।'},
      {page:'requests', icon:'users', title:'অনুরোধ ও আবেদন পর্যালোচনা করুন', description:'নিজের জমা দেওয়া আবেদন track করুন এবং আপনার Opportunity-তে আসা application review করুন। Direct team invitation আলাদা Phase 8 workflow-তে আসবে।', tip:'সিদ্ধান্ত নেওয়ার আগে applicant-এর statement ও Opportunity-র প্রেক্ষাপট দেখুন।'},
      {page:'messages', icon:'message', title:'আলোচনা এক জায়গায় রাখুন', description:'প্রজেক্টের আলোচনা ও পরবর্তী পদক্ষেপ approved team member-দের সঙ্গে সহজে খুঁজে পাবেন।', tip:'পাবলিক মেসেজে গোপনীয় তথ্য দেবেন না।'},
      {page:'feedback', icon:'star', title:'ন্যায্য reputation তৈরি করুন', description:'যাচাইকৃত সহযোগিতা শেষে অবদান, নির্ভরযোগ্যতা, teamwork ও যোগাযোগ নিয়ে structured feedback দিন।', tip:'Feedback বাস্তব project participation-এর ভিত্তিতে হবে।'},
      {page:'portfolio', icon:'file', title:'গবেষণার কাজ তুলে ধরুন', description:'প্রকাশনা না থাকলেও সম্পন্ন প্রজেক্ট, প্রমাণিত দক্ষতা ও collaborator-confirmed অবদান দেখাতে পারবেন।', tip:'প্রমাণের link যোগ করুন এবং তথ্য সঠিক রাখুন।'},
      {page:'saved', icon:'bookmark', title:'সেভ করা গবেষক ও সুযোগ ফিরে দেখুন', description:'পছন্দের গবেষক এবং research opportunity একটি ব্যক্তিগত shortlist-এ রাখুন, পরে আবার দেখতে পারবেন।', tip:'প্রোফাইল বা opportunity card থেকে save করুন।'},
      {page:'notifications', icon:'bell', title:'গুরুত্বপূর্ণ আপডেট জানুন', description:'নতুন collaboration request, project milestone, match alert এবং feedback window এক জায়গায় দেখুন।', tip:'কোন notification পাবেন তা Settings-এ ঠিক করুন।'},
      {page:'settings', icon:'settings', title:'পছন্দ ও গোপনীয়তা ঠিক করুন', description:'ভাষা, theme, profile visibility এবং notification নিয়ন্ত্রণ করুন। Private project তথ্য default-ভাবে সুরক্ষিত থাকে।', tip:'নিচের ডান পাশের assistant থেকে আবার গাইড চালাতে পারবেন।'}
    ],
    faculty: [
      {page:'dashboard', icon:'home', title:'আপনার faculty workspace', description:'চলমান প্রজেক্ট, সহযোগিতার অনুরোধ, প্রাসঙ্গিক গবেষক ও গুরুত্বপূর্ণ activity এক জায়গায় দেখুন।', tip:'গবেষক খোঁজা বা team recruit করার জন্য quick action ব্যবহার করুন।'},
      {page:'opportunities', icon:'book', title:'গবেষণার সুযোগ প্রকাশ করুন', description:'গবেষণার প্রশ্ন, project stage, প্রয়োজনীয় দক্ষতা, opening, সময় এবং deliverable উল্লেখ করুন।', tip:'প্রয়োজনীয়তা যত নির্দিষ্ট হবে, আবেদন তত প্রাসঙ্গিক হবে।'},
      {page:'discover', icon:'search', title:'শিক্ষার্থী ও সহকর্মী খুঁজুন', description:'বিভাগের বাইরে থেকেও topic, skill ও research method দিয়ে সম্ভাব্য collaborator খুঁজুন।', tip:'শুধু title নয়, profile evidence ও availability দেখুন।'},
      {page:'matches', icon:'sparkles', title:'ব্যাখ্যাসহ match দেখুন', description:'নির্দিষ্ট গবেষণা লক্ষ্যের সঙ্গে কারা মানানসই তা দেখুন। topic, skill, availability ও goal alignment-এর breakdown খুলে পড়ুন।', tip:'Match score কেবল সহায়ক signal, academic evaluation নয়।'},
      {page:'projects', icon:'folder', title:'গবেষণা প্রজেক্ট পরিচালনা করুন', description:'Private project তৈরি করুন, lifecycle transition পরিচালনা করুন এবং milestone track করুন। Team membership ও contribution record পরবর্তী phase-এর অংশ।', tip:'গবেষণার লক্ষ্য পরিষ্কার রাখুন এবং কাজ এগোলে milestone update করুন।'},
      {page:'requests', icon:'users', title:'প্রাপ্ত আবেদন পর্যালোচনা করুন', description:'আপনার সব Opportunity-তে আসা আবেদন এক জায়গায় দেখুন, applicant-এর statement পড়ুন এবং গ্রহণ, প্রত্যাখ্যান বা review status নির্ধারণ করুন।', tip:'Application গ্রহণ করলেই applicant Project member হয় না; Phase 8-এর explicit team invitation প্রয়োজন হবে।'},
      {page:'messages', icon:'message', title:'সহযোগীদের সঙ্গে যোগাযোগ রাখুন', description:'অনুমোদিত project member-দের আলোচনা ও পরবর্তী পদক্ষেপ এক জায়গায় রাখুন।', tip:'স্পষ্ট ও সম্মানজনক যোগাযোগ বজায় রাখুন।'},
      {page:'feedback', icon:'star', title:'Structured feedback দিন', description:'যাচাইকৃত collaboration শেষে contribution, reliability, communication ও teamwork-এর ভিত্তিতে মতামত দিন।', tip:'Feedback ন্যায্য, প্রাসঙ্গিক ও evidence-aware হওয়া উচিত।'},
      {page:'portfolio', icon:'file', title:'গবেষণা অবদান দেখুন', description:'কোনো গবেষকের সম্পন্ন কাজ, প্রদর্শিত skill এবং নিশ্চিত contribution portfolio থেকে বুঝুন।', tip:'শুধু publication count দিয়ে সম্ভাবনা বিচার করবেন না।'},
      {page:'saved', icon:'bookmark', title:'পছন্দের research shortlist-এ রাখুন', description:'আকর্ষণীয় গবেষক ও opportunity সেভ করে পরে collaboration পরিকল্পনার সময় আবার দেখতে পারবেন।', tip:'Saved items থেকে সম্ভাব্য পরবর্তী পদক্ষেপ গুছিয়ে নিন।'},
      {page:'notifications', icon:'bell', title:'গুরুত্বপূর্ণ আপডেট দেখুন', description:'নতুন অনুরোধ, project milestone এবং feedback window notification center থেকে দেখুন।', tip:'Settings-এ আপনার প্রয়োজনীয় alert চালু করুন।'},
      {page:'settings', icon:'settings', title:'পছন্দ ও গোপনীয়তা পরিচালনা করুন', description:'ভাষা, theme, profile visibility এবং notification সেট করুন। unpublished research ও private project content সুরক্ষিত রাখুন।', tip:'প্রয়োজনে floating assistant থেকে এই guide আবার চালাতে পারবেন।'}
    ],
    admin: [
      {page:'admin-overview', icon:'home', title:'প্রশাসনিক overview', description:'Authenticated Admin account এবং backend-এর বর্তমান pending affiliation-verification queue-এর সারাংশ দেখুন।', tip:'শুধু protected backend queue থেকে আসা record-ই review করুন।'},
      {page:'admin-verification', icon:'shield', title:'বিশ্ববিদ্যালয়ের পরিচয় যাচাই', description:'Private ID-card evidence দেখুন, প্রয়োজন হলে case audit পরীক্ষা করুন এবং কারণসহ approve/reject সিদ্ধান্ত দিন।', tip:'Email OTP mailbox access যাচাই করে; affiliation নিশ্চিত হয় Admin-এর ID-card review-এর মাধ্যমে।'},
      {page:'admin-audit', icon:'clipboard', title:'Affiliation audit history', description:'এই session-এ queue থেকে পাওয়া verification case-এর document-view ও decision audit event দেখুন।', tip:'এটি affiliation verification audit; collaboration request history আলাদা page-এ আছে।'},
      {page:'admin-collaboration-audit', icon:'clipboard', title:'Collaboration Request Audit History', description:'Opportunity Application, Opportunity Invitation এবং Project Invitation-এর immutable history request, actor বা সময় দিয়ে খুঁজুন।', tip:'এই read-only Admin page-এ audit event edit বা delete করা যায় না।'},
      {page:'admin-opportunities', icon:'book', title:'Opportunity moderation', description:'Opportunity খুঁজুন, visibility hide/restore করুন এবং কারণসহ soft-remove করে immutable audit history সংরক্ষণ করুন।', tip:'Moderation কোনো Opportunity বা তার collaboration history hard-delete করে না।'},
      {page:'settings', icon:'settings', title:'Workspace পছন্দ সেট করুন', description:'ভাষা, theme এবং local display preferences পরিবর্তন করুন।', tip:'Admin account-এর researcher profile visibility প্রয়োজন হয় না।'}
    ]
  }
};

function getGuideSteps(role, lang) {
  return guideContent[lang]?.[role] || guideContent.en[role] || guideContent.en.public;
}

function Icon({ name='help' , size=18, className='' }) {
  const p={search:<><circle cx="10.8" cy="10.8" r="6.8"/><path d="m16 16 4 4"/></>,home:<><path d="m3 10 9-7 9 7M5 9v11h14V9M9 20v-6h6v6"/></>,users:<><circle cx="9" cy="8" r="3"/><path d="M3 20c.4-3 2.5-5 6-5s5.5 2 6 5M16 5a3 3 0 0 1 0 6M17 15c2 .5 3.5 2 4 4"/></>,book:<><path d="M4 4h15v16H6a2 2 0 0 0-2 2V4Z"/><path d="M4 17a2 2 0 0 1 2-2h13M8 8h7M8 11h7"/></>,folder:<><path d="M3 6a2 2 0 0 1 2-2h5l2 2h7a2 2 0 0 1 2 2v10a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2zM3 9h18"/></>,message:<><path d="M21 11.5a8.5 8.5 0 0 1-9 8.5 10 10 0 0 1-4-.9L3 21l1-4A8.5 8.5 0 1 1 21 11.5Z"/><path d="M8 11h8M8 14h5"/></>,star:<path d="m12 3 2.7 5.5 6.1.9-4.4 4.3 1 6.1-5.4-2.9-5.4 2.9 1-6.1L3.2 9.4l6.1-.9z"/>,bookmark:<path d="M6 4a1 1 0 0 1 1-1h10a1 1 0 0 1 1 1v17l-6-4-6 4z"/>,settings:<><circle cx="12" cy="12" r="3"/><path d="M19 13.5l2 1.5-2 3-2-.6a7 7 0 0 1-2 1l-.3 2h-3.4l-.3-2a7 7 0 0 1-2-1l-2 .6-2-3 2-1.5a7 7 0 0 1 0-3l-2-1.5 2-3 2 .6a7 7 0 0 1 2-1l.3-2h3.4l.3 2a7 7 0 0 1 2 1l2-.6 2 3-2 1.5a7 7 0 0 1 0 3Z" transform="translate(-1 -1) scale(1.08)"/></>,bell:<><path d="M18 8a6 6 0 0 0-12 0c0 7-3 7-3 9h18c0-2-3-2-3-9M10 21h4"/></>,shield:<><path d="M12 22s8-4 8-11V5l-8-3-8 3v6c0 7 8 11 8 11Z"/><path d="m9 12 2 2 4-4"/></>,check:<path d="m5 12 4 4L19 6"/>, 'check-circle':<><circle cx="12" cy="12" r="9"/><path d="m8 12 2.5 2.5L16 9"/></>,clock:<><circle cx="12" cy="12" r="9"/><path d="M12 7v5l3 2"/></>,plus:<path d="M12 5v14M5 12h14"/>, 'arrow-up-right':<path d="M7 17 17 7M7 7h10v10"/>,info:<><circle cx="12" cy="12" r="9"/><path d="M12 11v5m0-8h.01"/></>,user:<><circle cx="12" cy="8" r="4"/><path d="M4 21c.5-4 3.3-6 8-6s7.5 2 8 6"/></>,shuffle:<><path d="m18 14 3 3-3 3M3 7h3c5 0 7 10 12 10h3M18 4l3 3-3 3M3 17h3c2 0 3.5-1.5 5-4m2-4c1.3-1.2 2.7-2 5-2h3"/></>,sliders:<><path d="M4 21v-7m0-4V3m8 18v-9m0-4V3m8 18v-5m0-4V3M1 14h6m2-6h6m2 8h6"/></>,quote:<path d="M10 11H5a2 2 0 0 0-2 2v4a2 2 0 0 0 2 2h4a2 2 0 0 0 2-2v-6ZM21 11h-5a2 2 0 0 0-2 2v4a2 2 0 0 0 2 2h4a2 2 0 0 0 2-2v-6ZM11 11a7 7 0 0 0-7-7m17 7a7 7 0 0 0-7-7"/>,'arrow-right':<path d="M5 12h14m-6-6 6 6-6 6"/>, 'arrow-left':<path d="M19 12H5m6 6-6-6 6-6"/>, 'user-plus':<><circle cx="9" cy="8" r="3"/><path d="M3 20c.5-3.5 2.5-5.5 6-5.5s5.5 2 6 5.5M18 8v6m-3-3h6"/></>,lightbulb:<><path d="M9 18h6m-5 3h4m-3-18a6 6 0 0 0-3.5 10.9c.8.6 1.3 1.4 1.5 2.1h4c.2-.7.7-1.5 1.5-2.1A6 6 0 0 0 11 3Z"/><path d="M11 7v3m-1.5-1.5h3"/></>, 'chevron-down':<path d="m6 9 6 6 6-6"/>,sun:<><circle cx="12" cy="12" r="4"/><path d="M12 2v2m0 16v2M4.9 4.9l1.4 1.4m11.4 11.4 1.4 1.4M2 12h2m16 0h2M4.9 19.1l1.4-1.4m12.8-12.8 1.4-1.4"/></>,moon:<path d="M20.8 13A8.7 8.7 0 0 1 11 3.2 9 9 0 1 0 20.8 13Z"/>,globe:<><circle cx="12" cy="12" r="9"/><path d="M3 12h18M12 3a14 14 0 0 1 0 18M12 3a14 14 0 0 0 0 18"/></>,menu:<path d="M4 6h16M4 12h16M4 18h16"/>,x:<path d="m6 6 12 12M18 6 6 18"/>,filter:<><path d="M4 5h16M7 12h10M10 19h4"/><circle cx="8" cy="5" r="1"/><circle cx="14" cy="12" r="1"/></>,calendar:<><rect x="3" y="5" width="18" height="16" rx="2"/><path d="M16 3v4M8 3v4M3 10h18"/></>,file:<><path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"/><path d="M14 2v6h6M8 13h8M8 17h8"/></>,trending:<path d="m3 17 6-6 4 4 8-9M15 6h6v6"/>,brain:<><path d="M12 18V5a3 3 0 0 0-6-1A4 4 0 0 0 4 11a4 4 0 0 0 3 7h5ZM12 18V5a3 3 0 0 1 6-1 4 4 0 0 1 2 7 4 4 0 0 1-3 7h-5Z"/><path d="M8 8h.1M16 8h.1M8 14h.1M16 14h.1"/></>,send:<><path d="m22 2-7 20-4-9-9-4Z"/><path d="M22 2 11 13"/></>,edit:<><path d="M12 20h9"/><path d="m16.5 3.5 4 4L9 19l-5 1 1-5Z"/></>,more:<><circle cx="5" cy="12" r="1"/><circle cx="12" cy="12" r="1"/><circle cx="19" cy="12" r="1"/></>,alert:<><path d="m10.3 3.8-7.8 13.4A2 2 0 0 0 4.2 20h15.6a2 2 0 0 0 1.7-2.8L13.7 3.8a2 2 0 0 0-3.4 0Z"/><path d="M12 9v4M12 17h.01"/></>,eye:<><path d="M2 12s3.5-7 10-7 10 7 10 7-3.5 7-10 7-10-7-10-7Z"/><circle cx="12" cy="12" r="3"/></>,sparkles:<><path d="m12 3 2 6 6 2-6 2-2 6-2-6-6-2 6-2z"/><path d="m19 15 1 2 2 1-2 1-1 2-1-2-2-1 2-1z"/></>,graduation:<><path d="m2 10 10-6 10 6-10 6z"/><path d="M6 12v5c3.5 3 8.5 3 12 0v-5M22 10v6"/></>,network:<><circle cx="12" cy="5" r="2.5"/><circle cx="5" cy="18" r="2.5"/><circle cx="19" cy="18" r="2.5"/><path d="m10.8 7.2-4.5 8.5m7-8.5 4.5 8.5M7.5 18h9"/></>,clipboard:<><rect x="5" y="4" width="14" height="17" rx="2"/><path d="M9 4V2h6v2M8 10h8M8 14h8M8 18h5"/></>,help:<><circle cx="12" cy="12" r="9"/><path d="M9.5 9a2.6 2.6 0 1 1 4.5 1.8c-1.2 1.1-2 1.5-2 3M12 17h.01"/></>,logout:<><path d="M10 17l5-5-5-5M15 12H3"/><path d="M12 3h6a2 2 0 0 1 2 2v14a2 2 0 0 1-2 2h-6"/></>,mail:<><rect x="3" y="5" width="18" height="14" rx="2"/><path d="m3 7 9 6 9-6"/></>,lock:<><rect x="4" y="10" width="16" height="11" rx="2"/><path d="M8 10V7a4 4 0 0 1 8 0v3M12 14v3"/></>,building:<><path d="M4 21V4l8-2v19M12 9h8v12M2 21h20"/><path d="M7 7h2M7 11h2M7 15h2M15 13h2M15 17h2"/></>,upload:<><path d="M12 16V4M7 9l5-5 5 5"/><path d="M4 16v4h16v-4"/></>, 'check-square':<><rect x="3" y="3" width="18" height="18" rx="3"/><path d="m7 12 3 3 7-7"/></>, paperclip:<path d="m8 12.5 7.5-7.5a3 3 0 0 1 4.2 4.2L10 19a5 5 0 0 1-7-7l9.2-9.2"/>, download:<><path d="M12 3v12m-5-5 5 5 5-5"/><path d="M4 19v2h16v-2"/></>};
  return <svg className={className} width={size} height={size} viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.8" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">{p[name] || p.help}</svg>;
}
import { AccountsPage, ProfileMenu, ThemeModal, usePalette, useStored, useAccountSync, Photo } from './AccountHub.jsx';
function Avatar({ initials, color='sage', size='md', verified=false }) { return <span className={`avatar avatar-${color} avatar-${size}`} aria-label={initials}>{initials}{verified && <span className="avatar-verified"><Icon name="check" size={9}/></span>}</span>; }
function Badge({ children, tone='neutral', dot=false }) { return <span className={`badge badge-${tone}`}>{dot && <i/>}{children}</span>; }
function Button({ children, icon, arrow, variant='primary', size='md', onClick, type='button', disabled=false, className='' }) { return <button type={type} disabled={disabled} data-arrow={arrow||undefined} className={`btn btn-${variant} btn-${size} ${className}`} onClick={onClick}>{icon && <Icon name={icon} size={size==='sm'?15:17}/>}<span>{children}</span></button>; }
function Toggle({ checked, onChange, label }) { return <button type="button" role="switch" aria-checked={checked} aria-label={label} className={`toggle ${checked?'is-on':''}`} onClick={()=>onChange(!checked)}><span/></button>; }

function applyThemeWithRipple(nextTheme, setTheme, event) {
  const root = document.documentElement;
  if (root.dataset.theme === nextTheme || root.dataset.themeTransition === 'true') return;

  const button = event?.currentTarget;
  const rect = button?.getBoundingClientRect?.();
  const hasPointerPosition = event && event.detail !== 0 && Number.isFinite(event.clientX) && Number.isFinite(event.clientY);
  const x = hasPointerPosition ? event.clientX : rect ? rect.left + rect.width / 2 : window.innerWidth / 2;
  const y = hasPointerPosition ? event.clientY : rect ? rect.top + rect.height / 2 : window.innerHeight / 2;
  const width = window.innerWidth;
  const height = window.innerHeight;
  const radius = Math.ceil(Math.hypot(Math.max(x, width - x), Math.max(y, height - y)) + 32);
  root.style.setProperty('--rc-theme-ripple-x', `${x}px`);
  root.style.setProperty('--rc-theme-ripple-y', `${y}px`);
  root.style.setProperty('--rc-theme-ripple-radius', `${radius}px`);

  if (button instanceof HTMLElement && rect) {
    button.style.setProperty('--rc-toggle-wave-x', `${x - rect.left}px`);
    button.style.setProperty('--rc-toggle-wave-y', `${y - rect.top}px`);
    button.classList.remove('rc-theme-wave-active');
    void button.offsetWidth;
    button.classList.add('rc-theme-wave-active');
    window.setTimeout(() => button.classList.remove('rc-theme-wave-active'), 820);
  }

  const reduceMotion = window.matchMedia?.('(prefers-reduced-motion: reduce)').matches;
  if (!reduceMotion && typeof document.startViewTransition === 'function') {
    root.dataset.themeTransition = 'true';
    try {
      const transition = document.startViewTransition(() => {
        flushSync(() => setTheme(nextTheme));
        root.dataset.theme = nextTheme;
      });
      const clearTransition = () => {
        delete root.dataset.themeTransition;
        root.style.removeProperty('--rc-theme-ripple-x');
        root.style.removeProperty('--rc-theme-ripple-y');
        root.style.removeProperty('--rc-theme-ripple-radius');
      };
      transition.finished.then(clearTransition, clearTransition);
      return;
    } catch (error) {
      delete root.dataset.themeTransition;
    }
  }

  setTheme(nextTheme);
  root.dataset.theme = nextTheme;
  root.style.removeProperty('--rc-theme-ripple-x');
  root.style.removeProperty('--rc-theme-ripple-y');
  root.style.removeProperty('--rc-theme-ripple-radius');
}

function SessionRestoreSkeleton({ isAdmin = false, theme = 'dark', collapsed = false }) {
  const adminNav = [
    { section: 'Administration', items: ['Overview', 'Manage users', 'Verification queue', 'Affiliation audit history', 'Collaboration request audit history'], active: 0 },
    { section: 'Your space', items: ['Settings'], active: -1 },
  ];
  const researcherNav = [
    { section: 'Workspace', items: ['Home', 'My research profile', 'Discover researchers', 'Opportunities', 'Matches'], active: 0 },
    { section: 'Your space', items: ['Projects', 'Requests', 'Messages', 'Feedback', 'Portfolio', 'Saved', 'Notifications', 'Settings'], active: -1 },
  ];
  const navGroups = isAdmin ? adminNav : researcherNav;
  const chartBars = [40, 66, 51, 78, 58, 88];
  const linePoints = 'M 38 118 C 75 114, 85 102, 117 106 S 165 92, 198 95 S 245 72, 276 78 S 326 58, 354 62 S 405 36, 432 31';
  const renderMetric = (key, live = false, visual = 'bars', tone = 'neutral') => (
    <article className={`acc-kpi acc-kpi-${tone} rg-admin-skeleton-kpi ${live ? 'rg-admin-skeleton-kpi-live' : ''}`} key={key} aria-hidden="true">
      <div className="acc-kpi-top">
        <span className="acc-kpi-heading">
          <span className="acc-kpi-icon rg-restore-block" />
          <small><i className="rg-restore-block" /></small>
        </span>
        <span className={`acc-kpi-source ${live ? 'acc-kpi-source-live' : ''}`}><i className="rg-restore-block" /></span>
      </div>
      <strong><span className="acc-skeleton acc-skeleton-metric" /></strong>
      <span className="acc-kpi-foot"><i className="rg-restore-block" /></span>
      {visual === 'ring' ? (
        <span className="acc-kpi-micro acc-kpi-micro-ring rg-admin-micro-skeleton"><i className="rg-restore-block" /></span>
      ) : visual === 'line' ? (
        <svg className="acc-kpi-micro acc-kpi-micro-line rg-admin-micro-skeleton" viewBox="0 0 76 42"><path d="M2 31 C12 29 15 15 25 19 S39 33 48 14 S63 15 74 5" /></svg>
      ) : (
        <span className={`acc-kpi-micro ${visual === 'single' ? 'acc-kpi-micro-single' : 'acc-kpi-micro-bars'} rg-admin-micro-skeleton`}>
          {(visual === 'single' ? [72] : [38,64,49,82,58,94,72,88]).map((height,index)=><i className="rg-restore-block" style={{height:`${height}%`}} key={index}/>) }
        </span>
      )}
    </article>
  );
  const renderDonutPanel = (key, live = false) => (
    <section className="acc-panel acc-chart-panel rg-admin-skeleton-chart-panel" key={key} aria-hidden="true">
      <div className="acc-panel-heading"><div><span className="acc-eyebrow"><i className="rg-restore-block" /></span><h2><i className="rg-restore-block" /></h2></div><span className={`acc-sample-pill ${live ? 'acc-live-pill' : ''}`}><i className="rg-restore-block" /></span></div>
      <div className="acc-donut-layout">
        {live ? (
          <div className="acc-donut acc-donut-loading">
            <span className="acc-donut-skeleton-ring" aria-hidden="true" />
            <div className="acc-donut-hole"><span className="acc-skeleton acc-skeleton-donut-center" aria-hidden="true"/><small>Total</small></div>
          </div>
        ) : (
          <div className="acc-donut rg-admin-donut-chart-skeleton" aria-hidden="true">
            <svg className="acc-donut-svg" viewBox="0 0 220 220">
              <circle className="acc-donut-track" cx="110" cy="110" r="78" />
              <circle className="acc-donut-segment" cx="110" cy="110" r="78" strokeDasharray="150 490" /><circle className="acc-donut-segment" cx="110" cy="110" r="78" strokeDasharray="116 490" strokeDashoffset="-157" /><circle className="acc-donut-segment" cx="110" cy="110" r="78" strokeDasharray="94 490" strokeDashoffset="-280" /><circle className="acc-donut-segment" cx="110" cy="110" r="78" strokeDasharray="115 490" strokeDashoffset="-381" />
            </svg>
            <div className="acc-donut-hole"><strong className="acc-skeleton acc-skeleton-donut-center" aria-hidden="true"/><small>Total</small></div>
          </div>
        )}
        {live ? (
          <div className="acc-legend-skeleton">
            {Array.from({ length: 3 }, (_, index) => <div className="acc-legend-skeleton-row" key={index}><i className="acc-skeleton acc-skeleton-dot" /><i className="acc-skeleton" /><i className="acc-skeleton acc-skeleton-value" /><i className="acc-skeleton acc-skeleton-percent" /></div>)}
          </div>
        ) : (
          <div className="acc-legend rg-admin-legend-skeleton">
            {Array.from({ length: 4 }, (_, index) => <div className="acc-legend-row" key={index}><span className="acc-legend-dot rg-restore-block" /><span className="rg-restore-block" /><b className="rg-restore-block" /><small className="rg-restore-block" /></div>)}
          </div>
        )}
      </div>
      <p className="acc-panel-note"><i className="rg-restore-block" /></p>
    </section>
  );
  const renderBarPanel = () => (
    <section className="acc-panel acc-chart-panel rg-admin-skeleton-chart-panel" aria-hidden="true">
      <div className="acc-panel-heading"><div><span className="acc-eyebrow"><i className="rg-restore-block" /></span><h2><i className="rg-restore-block" /></h2></div><span className="acc-sample-pill"><i className="rg-restore-block" /></span></div>
      <div className="acc-bar-plot rg-admin-bar-skeleton">
        <div className="acc-bar-axis">{[0,1,2,3].map((index)=><span key={index}><i className="rg-restore-block" /></span>)}</div>
        <div className="acc-bar-chart">
          {chartBars.map((height, index) => <div className="acc-bar-column" key={index}><div className="acc-bar-value"><i className="rg-restore-block" /></div><div className="acc-bar-track"><i className="rg-restore-block" style={{ height: `${height}%` }} /></div><small><i className="rg-restore-block" /></small></div>)}
        </div>
      </div>
      <div className="acc-chart-unit"><i className="rg-restore-block" /></div>
      <p className="acc-panel-note"><i className="rg-restore-block" /></p>
    </section>
  );
  const renderLinePanel = () => (
    <section className="acc-panel acc-chart-panel acc-line-panel rg-admin-skeleton-chart-panel" aria-hidden="true">
      <div className="acc-panel-heading"><div><span className="acc-eyebrow"><i className="rg-restore-block" /></span><h2><i className="rg-restore-block" /></h2></div><span className="acc-sample-pill"><i className="rg-restore-block" /></span></div>
      <div className="acc-line-summary"><strong className="rg-restore-block" /><span className="rg-restore-block" /></div>
      <svg className="acc-line-chart rg-admin-line-skeleton" viewBox="0 0 470 190" aria-hidden="true">
        <defs><linearGradient id="acc-line-fill" x1="0" x2="0" y1="0" y2="1"><stop offset="0%" stopColor="#d4d4d8" stopOpacity=".30"/><stop offset="100%" stopColor="#d4d4d8" stopOpacity="0"/></linearGradient></defs>
        {[44, 82, 120, 158].map((y) => <line key={y} className="acc-line-grid" x1="28" x2="448" y1={y} y2={y} />)}
        <g className="acc-line-axis"><text x="2" y="47">300</text><text x="2" y="85">200</text><text x="2" y="123">100</text><text x="10" y="161">0</text></g>
        <path className="acc-line-area" d={`${linePoints} L 432 174 L 38 174 Z`} />
        <path d={linePoints} className="acc-line-path" />
        {[38,117,196,275,354,432].map((x,index)=><g key={index}><circle className="acc-line-point-halo" cx={x} cy={[118,106,95,78,62,31][index]} r="7"/><circle className="acc-line-point" cx={x} cy={[118,106,95,78,62,31][index]} r="3.5"/></g>)}
      </svg>
      <div className="acc-line-data-row">{chartBars.map((_, index) => <div key={index}><b className="rg-restore-block" /><small className="rg-restore-block" /></div>)}</div>
      <div className="acc-chart-unit"><i className="rg-restore-block" /></div>
      <p className="acc-panel-note"><i className="rg-restore-block" /></p>
    </section>
  );
  const renderSectionIntro = (width = 'wide', withNote = false, badgeType = 'sample') => (
    <div className="acc-section-intro">
      <div><span className="acc-eyebrow"><i className="rg-restore-block" /></span><h2><i className={`rg-section-title rg-restore-block ${width === 'short' ? 'is-short' : ''}`} /></h2>{withNote && <p><i className="rg-section-copy rg-restore-block" /><i className="rg-section-copy is-short rg-restore-block" /></p>}</div>
      {badgeType === 'live' ? <span className="acc-live-badge"><i className="rg-restore-block" /><span className="rg-admin-live-label rg-restore-block" /></span> : <span className="acc-sample-note"><i className="rg-section-badge rg-restore-block" /></span>}
    </div>
  );
  const renderTableRows = (rows = 5, columns = 6) => Array.from({ length: rows }, (_, row) => (
    <tr key={row}>{Array.from({ length: columns }, (_, column) => <td key={column}><span className={`rg-table-cell rg-restore-block col-${column}`} /></td>)}</tr>
  ));

  return (
    <div
      className={`app-root rg-session-skeleton ${collapsed ? 'sidebar-is-collapsed' : ''}`}
      data-variant={isAdmin ? 'admin' : 'researcher'}
      data-theme={theme}
      role="status"
      aria-live="polite"
      aria-busy="true"
      aria-label="Restoring your secure Research Gate session"
    >
      <div className="sidebar-backdrop" aria-hidden="true" />
      <aside className={`sidebar rg-restore-live-sidebar ${collapsed ? 'is-collapsed' : ''}`} aria-hidden="true">
        <div className="sidebar-brand-row">
          <button className="sidebar-brand" type="button" tabIndex={-1} disabled><span className="brand-mark rg-restore-block" /><span><strong className="rg-restore-block" /><small className="rg-restore-block" /></span></button>
          <button className="sidebar-collapse-toggle rg-restore-block" type="button" tabIndex={-1} disabled><i /></button>
        </div>
        <div className="workspace-chip"><span className="workspace-dot" /><span className="rg-restore-block" /><i className="rg-restore-block" /></div>
        <div className="sidebar-scroll" id="research-gate-sidebar-navigation">
          <div className="sidebar-selection-indicator" aria-hidden="true" />
          {navGroups.map((group, groupIndex) => (
            <div className="nav-group" key={group.section}>
              <div className="nav-label"><i className="rg-restore-block" /></div>
              {group.items.map((item, index) => (
                <button className={`nav-item ${index === group.active ? 'active' : ''}`} type="button" tabIndex={-1} disabled key={item}>
                  <span className="rg-restore-nav-icon rg-restore-block" />
                  <span className="nav-item-label"><i className="rg-restore-block" /></span>
                </button>
              ))}
            </div>
          ))}
        </div>
        <div className="sidebar-bottom">
          <div className="sidebar-user"><span className="avatar rg-restore-user-avatar rg-restore-block" /><div><b className="rg-restore-block" /><small className="rg-restore-block" /></div><button className="icon-button small rg-restore-user-settings rg-restore-block" type="button" tabIndex={-1} disabled /></div>
          <button className="sign-out-button" type="button" tabIndex={-1} disabled><i className="rg-restore-nav-icon rg-restore-block" /><span className="rg-restore-block" /></button>
        </div>
      </aside>

      <div className="app-main rg-restore-app-main">
        <header className="app-topbar rg-restore-live-topbar" aria-hidden="true">
          <button className="icon-button menu-trigger rg-restore-block" type="button" tabIndex={-1} disabled><i /></button>
          <div className="breadcrumbs"><span className="rg-restore-block" /><i /><b className="rg-restore-block" /></div>
          {isAdmin && <nav className="workspace-quicklinks" aria-label="Admin quick access">{['overview','verification','audit'].map((item,index)=><button type="button" tabIndex={-1} disabled className={`rg-restore-quick-link ${index===0?'active':''}`} key={item}><i className="rg-restore-block"/><span className="rg-restore-block"/></button>)}</nav>}
          <div className="topbar-actions"><button className="language-button rg-restore-language" type="button" tabIndex={-1} disabled><i className="rg-restore-block"/><span className="rg-restore-block"/></button><button className="nav-icon-control rg-restore-theme" type="button" tabIndex={-1} disabled><i className="rg-restore-block"/></button><button className="topbar-profile" type="button" tabIndex={-1} disabled><span className="rg-restore-top-avatar rg-restore-block"/><i className="rg-restore-block"/></button></div>
        </header>
        <div className="demo-strip backend-connected-strip rg-restore-live-demo-strip" aria-hidden="true"><span className="demo-dot"/><strong className="rg-restore-demo-status rg-restore-block"/><span className="strip-separator">·</span><span className="rg-restore-demo-copy rg-restore-block"/><button className="rg-restore-demo-action" type="button" tabIndex={-1} disabled><i className="rg-restore-block"/><span className="rg-restore-block"/></button></div>

        {isAdmin ? (
          <main className="page-content rg-restore-page-content" aria-hidden="true">
            <div className="acc-shell rg-admin-dashboard-skeleton">
              <section className="acc-header">
                <div className="acc-header-copy"><div className="acc-kicker"><span className="acc-kicker-mark rg-restore-block" /><i className="rg-admin-header-kicker-text rg-restore-block" /></div><h1><i className="rg-admin-header-title rg-restore-block" /></h1><p><i className="rg-admin-header-copy rg-restore-block" /><i className="rg-admin-header-copy is-short rg-restore-block" /></p></div>
                <div className="acc-header-status"><span className="acc-status-live"><i className="rg-restore-block" /><b className="rg-admin-status-chip rg-restore-block" /></span><span className="acc-status-sample"><i className="rg-restore-block" /><b className="rg-admin-status-chip is-wide rg-restore-block" /></span><div className="acc-admin-chip"><span className="rg-admin-admin-avatar rg-restore-block" /><div><b className="rg-restore-block" /><small className="rg-restore-block" /></div></div></div>
              </section>
              <section className="acc-truth-banner"><span className="acc-truth-icon rg-restore-block" /><p><b className="rg-admin-truth-lead rg-restore-block" /><i className="rg-admin-truth-lines"><i className="rg-restore-block" /><i className="rg-restore-block" /></i></p></section>

              <section className="acc-admin-quick-actions">
                {Array.from({ length: 3 }, (_, index) => <button type="button" disabled tabIndex={-1} className="acc-admin-action-card" key={index}><span className={`acc-admin-action-icon ${['acc-action-users','acc-action-review','acc-action-audit'][index]}`}><i className="rg-restore-block" /></span><span className="acc-admin-action-copy"><b className="rg-restore-block" /><small className="rg-restore-block" /><em className="rg-restore-block" /></span><span className="acc-admin-action-arrow"><i className="rg-restore-block" /></span></button>)}
              </section>

              <section className="acc-kpi-grid acc-kpi-grid-live" aria-label="Live metrics skeleton">{[['line','pink'],['ring','green'],['line','yellow'],['ring','neutral']].map(([visual,tone], index) => renderMetric(`live-${index}`, true, visual, tone))}</section>
              <div className="acc-secondary-analytics-body acc-all-analytics">
              <section className="acc-kpi-grid" aria-label="Research metrics skeleton">{[['bars','lilac'],['single','green'],['bars','blue'],['bars','orange']].map(([visual,tone], index) => renderMetric(`sample-${index}`, false, visual, tone))}</section>

              {renderSectionIntro('wide')}
              <section className="acc-chart-grid">
                {renderDonutPanel('research-lifecycle')}
                {renderBarPanel()}
                {renderDonutPanel('affiliation-verification', true)}
                {renderLinePanel()}
              </section>

              {renderSectionIntro('wide', true)}
              <section className="acc-panel acc-table-panel rg-admin-skeleton-table-panel">
                <div className="acc-panel-heading"><div><span className="acc-eyebrow"><i className="rg-restore-block" /></span><h2><i className="rg-chart-heading rg-restore-block" /></h2></div></div>
                <div className="acc-table-scroll"><table className="acc-table"><thead><tr>{Array.from({ length: 6 }, (_, index) => <th key={index}><i className="rg-restore-block" /></th>)}</tr></thead><tbody>{renderTableRows(5, 6)}</tbody></table></div>
                <div className="acc-table-footnote"><i className="rg-table-footnote rg-restore-block" /></div>
              </section>

              <div className="acc-operational-grid">
                <section className="acc-panel acc-queue-panel">
                  <div className="acc-panel-heading"><div><span className="acc-eyebrow"><i className="rg-restore-block" /></span><h2><i className="rg-chart-heading rg-restore-block" /></h2></div><button className="acc-text-button rg-panel-action" type="button" tabIndex={-1} disabled><i className="rg-restore-block"/><span><i className="rg-restore-block"/></span></button></div>
                  <div className="acc-queue-count-row"><div><span className="acc-skeleton acc-skeleton-queue-count" aria-hidden="true"/><span className="rg-restore-block" /></div><span className="acc-live-badge rg-admin-skeleton-live-badge"><i /></span></div>
                  <div className="acc-queue-progress is-loading"><i /></div>
                  <p className="acc-panel-note"><i className="rg-queue-note rg-restore-block" /></p>
                  <div className="acc-queue-skeleton">{Array.from({ length: 3 }, (_, index) => <div className="acc-queue-skeleton-row" key={index}><i className="acc-skeleton acc-queue-skeleton-avatar" /><span className="acc-queue-skeleton-copy"><i className="acc-skeleton" /><i className="acc-skeleton" /></span><i className="acc-skeleton acc-queue-skeleton-status" /></div>)}</div>
                  <button className="acc-primary-button rg-admin-skeleton-button" type="button" tabIndex={-1} disabled><i className="rg-restore-block"/><span className="rg-restore-block"/></button>
                </section>
                <section className="acc-panel acc-activity-panel">
                  <div className="acc-panel-heading"><div><span className="acc-eyebrow"><i className="rg-restore-block" /></span><h2><i className="rg-chart-heading rg-restore-block" /></h2></div></div>
                  <span className="acc-sample-pill acc-activity-label rg-admin-skeleton-source"><i className="rg-restore-block" /></span>
                  <div className="acc-event-list">{Array.from({ length: 5 }, (_, index) => <div className="acc-event-row" key={index}><span className="acc-event-dot rg-admin-event-dot rg-restore-block" /><div><span className="acc-event-type rg-event-type rg-restore-block" /><b className="rg-restore-block" /><small className="rg-restore-block" /></div><time className="rg-restore-block" /></div>)}</div>
                  <p className="acc-panel-note"><i className="rg-queue-note rg-restore-block" /></p><button className="acc-secondary-button rg-admin-skeleton-button secondary" type="button" tabIndex={-1} disabled><i className="rg-restore-block"/><span className="rg-restore-block"/></button>
                </section>
              </div>

              {renderSectionIntro('wide', true, 'live')}
              <section className="acc-panel acc-account-console">
                <div className="acc-account-counts">{Array.from({ length: 3 }, (_, index) => <div key={index}><span className="rg-restore-block" /><b className="rg-restore-block" /><small className="rg-restore-block" /></div>)}</div>
                <div className="acc-account-console-foot"><div><b className="rg-restore-block" /><p><i className="rg-restore-block" /><i className="rg-restore-block" /></p></div><button className="acc-primary-button rg-admin-skeleton-button" type="button" tabIndex={-1} disabled><i className="rg-restore-block"/><span className="rg-restore-block"/></button></div>
              </section>

              <div className="acc-lower-grid">
                <section className="acc-panel acc-session-panel">
                  <div className="acc-panel-heading"><div><span className="acc-eyebrow"><i className="rg-restore-block" /></span><h2><i className="rg-chart-heading rg-restore-block" /></h2></div></div>
                  <div className="acc-session-summary"><strong className="rg-restore-block" /><div><b className="rg-restore-block" /><small className="rg-restore-block" /></div><span className="acc-sample-pill rg-admin-skeleton-source"><i className="rg-restore-block"/></span></div>
                  <div className="acc-session-list">{Array.from({ length: 5 }, (_, index) => <div className="acc-session-row" key={index}><span className="acc-presence-dot rg-admin-presence-dot rg-restore-block" /><div className="acc-session-user"><b className="rg-restore-block" /><small className="rg-restore-block" /></div><div className="acc-session-context"><b className="rg-restore-block" /><small className="rg-restore-block" /></div></div>)}</div>
                  <div className="acc-table-footnote"><i className="rg-table-footnote rg-restore-block" /></div>
                </section>
              </div>

              <section className="acc-panel acc-control-notes">
                <div className="acc-panel-heading"><div><span className="acc-eyebrow"><i className="rg-restore-block" /></span><h2><i className="rg-chart-heading rg-restore-block" /></h2></div></div>
                <div className="acc-control-grid">{Array.from({ length: 4 }, (_, index) => <div key={index}><span className={`${index === 2 ? 'acc-control-sample' : 'acc-control-check'} rg-admin-control-icon rg-restore-block`} /><b className="rg-restore-block" /><small><i className="rg-restore-block"/><i className="rg-restore-block"/></small>{index === 2 ? <span className="acc-coming-soon rg-restore-block"/> : <button className="rg-admin-control-link" type="button" tabIndex={-1} disabled><i className="rg-restore-block"/></button>}</div>)}</div>
              </section>
              </div>
            </div>
          </main>
        ) : (
          <main className="page-content rg-restore-page-content" aria-hidden="true">
            <div className="rg-restore-researcher-layout">
              <div className="rg-restore-researcher-heading"><i className="rg-restore-block" /><i className="rg-restore-block" /><i className="rg-restore-block" /></div>
              <div className="rg-restore-researcher-metrics">{Array.from({ length: 4 }, (_, index) => <section className="rg-restore-researcher-card" key={index}><i className="rg-restore-block" /><b className="rg-restore-block" /><small className="rg-restore-block" /></section>)}</div>
              <div className="rg-restore-researcher-grid"><section className="rg-restore-researcher-card"><i className="rg-restore-block" /><i className="rg-restore-block" /><i className="rg-restore-block" /><i className="rg-restore-block" /></section><section className="rg-restore-researcher-card"><i className="rg-restore-block" /><i className="rg-restore-block" /><i className="rg-restore-block" /></section></div>
            </div>
          </main>
        )}
      </div>
    </div>
  );
}

function BackendMessagingRealtimeBridge({ enabled, userId }) {
  useEffect(() => {
    if (!enabled || !userId) return undefined;
    let active = true;
    let disconnect = null;
    import('./realtime-messaging.js')
      .then(({ connectResearchGateMessaging }) => {
        if (active) disconnect = connectResearchGateMessaging(userId);
      })
      .catch(() => {
        if (active) window.dispatchEvent(new CustomEvent('rg:messaging-status', {
          detail: { status: 'disconnected' },
        }));
      });
    return () => {
      active = false;
      disconnect?.();
    };
  }, [enabled, userId]);
  return null;
}

export default function App() {
  const [mode,setMode]=useState('public'), [page,setPage]=useState('home'), [authView,setAuthView]=useState(null);
  const [authSession,setAuthSession]=useState(()=>{try{return JSON.parse(sessionStorage.getItem('research-gate-session')||'null');}catch{return null;}});
  const [researchProfile,setResearchProfile]=useState(null), [availability,setAvailability]=useState({availabilityTimezone:'Asia/Dhaka',slots:[]});
  const [affiliations,setAffiliations]=useState([]), [affiliationsLoading,setAffiliationsLoading]=useState(false);
  const [adminQueue,setAdminQueue]=useState({items:[],page:0,size:20,totalElements:0,totalPages:0,hasNext:false});
  const [adminQueuePage,setAdminQueuePage]=useState(0), [adminQueueLoading,setAdminQueueLoading]=useState(false), [adminQueueError,setAdminQueueError]=useState('');
  const [adminKnownCases,setAdminKnownCases]=useState([]);
  const [profileMissing,setProfileMissing]=useState(false), [profileDraftName,setProfileDraftName]=useState(''), [profileSaving,setProfileSaving]=useState(false);
  const [sessionRestoring,setSessionRestoring]=useState(()=>{try{return JSON.parse(sessionStorage.getItem('research-gate-session')||'null')?.kind==='backend';}catch{return false;}});
  const [guideState,setGuideState]=useState(null);
  const [theme,setTheme]=useState(()=>localStorage.getItem('rc-theme')||'dark'), [lang,setLang]=useState(()=>localStorage.getItem('rc-lang')||'en');
  const [query,setQuery]=useState(''), [researcherFilter,setResearcherFilter]=useState('All departments'), [roleFilter,setRoleFilter]=useState('All roles'), [oppFilter,setOppFilter]=useState('All');
  const [savedIds,setSavedIds]=useState(['r3','o4']), [appliedIds,setAppliedIds]=useState(['o6']);
  const [backendSavedItems,setBackendSavedItems]=useState([]), [backendSavedLoading,setBackendSavedLoading]=useState(false), [backendSavedError,setBackendSavedError]=useState('');
  const [backendSavedActionKeys,setBackendSavedActionKeys]=useState(()=>new Set());
  const [backendNotificationUnreadCount,setBackendNotificationUnreadCount]=useState(0);
  const [backendMessageUnreadCount,setBackendMessageUnreadCount]=useState(0);
  const [backendNotificationArrival,setBackendNotificationArrival]=useState(null);
  const [requestsInitialTab,setRequestsInitialTab]=useState('received');
  const backendSavedGenerationRef=useRef(0);
  const backendSavedMutationVersionRef=useRef(0);
  const backendSavedActionKeysRef=useRef(new Set());
  const backendNotificationMarkersRef=useRef({});
  const [savedSearches,setSavedSearches]=useState([{id:'ss1',query:'Medical AI',dept:'All departments',role:'All roles',alerts:true,created:'Nov 15, 2026'}]);
  const [requestRows,setRequestRows]=useState(seedRequests.map(x=>({...x}))), [opportunities,setOpportunities]=useState(seedOpportunities), [projects,setProjects]=useState(seedProjects), [feedbackRows,setFeedbackRows]=useState(seedFeedback);
  const [opportunityProjectDraft,setOpportunityProjectDraft]=useState(null), [opportunityCampaignToManage,setOpportunityCampaignToManage]=useState(null);
  const [verifications,setVerifications]=useState(seedVerifications), [reports,setReports]=useState(seedAdminReports), [adminUsers,setAdminUsers]=useState(seedAdminUsers), [auditRows,setAuditRows]=useState(seedAudit), [topicRows,setTopicRows]=useState(initialTopics);
  const [notifications,setNotifications]=useState([{id:'n1',title:'New collaborator match',text:'Samia Karim shares interests in medical data and literature review.',time:'2 hours ago',read:false,type:'match'},{id:'n2',title:'Project milestone approaching',text:'Model comparison review is due in 3 days.',time:'Yesterday',read:false,type:'project'},{id:'n3',title:'Feedback is ready',text:'A feedback window opened for Accessible Research Collaboration Tools.',time:'Yesterday',read:true,type:'feedback'}]);
  const [activities,setActivities]=useState(seedActivities), [messages,setMessages]=useState(seedMessages), [activeConversation,setActiveConversation]=useState('m1'), [messageDraft,setMessageDraft]=useState('');
  const [initialMessageConversation,setInitialMessageConversation]=useState(null);
  const [modal,setModal]=useState(null), [toast,setToast]=useState(''), [mobileNavOpen,setMobileNavOpen]=useState(false), [profileVisible,setProfileVisible]=useState('campus'), [emailAlerts,setEmailAlerts]=useState(true), [matchAlerts,setMatchAlerts]=useState(true), [projectReminders,setProjectReminders]=useState(true), [compactMode,setCompactMode]=useState(false);
  const [sidebarCollapsed,setSidebarCollapsed]=useState(()=>localStorage.getItem('rg-sidebar-collapsed')==='true');
  const t=(key)=>strings[lang]?.[key]||strings.en[key]||key;
  const isAdmin=mode==='admin';
  const backendUser=authSession?.kind==='backend';
  const backendSavedResearcherIds=useMemo(()=>new Set(backendSavedItems.filter((item)=>item.itemType==='RESEARCHER').map((item)=>item.itemId)),[backendSavedItems]);
  const backendSavedOpportunityIds=useMemo(()=>new Set(backendSavedItems.filter((item)=>item.itemType==='OPPORTUNITY').map((item)=>item.itemId)),[backendSavedItems]);
  const backendDisplayName=researchProfile?.displayName||authSession?.username||'Student researcher';
  const backendInitials=backendDisplayName.split(/\s+/).filter(Boolean).slice(0,2).map(part=>part[0]?.toUpperCase()).join('')||'RG';
  const currentUser=backendUser?{name:backendDisplayName,initials:backendInitials,role:authSession?.roles?.includes('ADMIN')?'Platform administrator':authSession?.roles?.includes('FACULTY')?'Faculty researcher':'Student researcher',dept:'DIU',color:'sage'}:mode==='faculty'?{name:'Faculty Demo',initials:'FD',role:'Faculty demo workspace',dept:'CSE',color:'sage'}:{name:'Researcher',initials:'RG',role:'Public visitor',dept:'DIU',color:'sage'};
  const accountEmail=backendUser?(authSession?.email||authSession?.universityEmail||authSession?.username||''):'';
  const accountId=String(authSession?.userId||'demo');
  const [photo,setPhoto]=useStored(`rc-photo:${accountId}`,'');
  const [paletteIndex,setPaletteIndex]=usePalette(theme);
  const [themesOpen,setThemesOpen]=useState(false), [accountSection,setAccountSection]=useState('');
  const [info,setInfo]=useStored(`rc-account:${accountId}`,{phone:'',github:'',linkedin:'',portfolio:'',skills:''});
  useAccountSync(backendUser,accountId,{photo,phone:info.phone||'',github:info.github||'',linkedin:info.linkedin||'',portfolio:info.portfolio||'',skills:info.skills||'',palette:paletteIndex,theme,lang,compact:compactMode,sidebar:sidebarCollapsed},s=>{const {photo:p,palette,theme:th,lang:l,compact,sidebar,...rest}=s;setPhoto(p);setInfo(rest);setPaletteIndex(palette);setTheme(th);setLang(l);setCompactMode(compact);setSidebarCollapsed(sidebar);},message=>notify(message));
  currentUser.photo=photo||(backendUser?researchProfile?.avatarUrl:'')||'';
  const refreshBackendMessageUnreadCount=async()=>{
    if(!backendUser||authSession?.roles?.includes('ADMIN')){setBackendMessageUnreadCount(0);return 0;}
    try{
      const result=await api.getMessageUnreadCount();
      const count=Math.max(0,Number(result?.unreadCount||0));
      setBackendMessageUnreadCount(count);
      return count;
    }catch(error){
      if(error?.status===401||error?.status===403)setBackendMessageUnreadCount(0);
      return null;
    }
  };
  useEffect(()=>{
    if(!backendUser||authSession?.roles?.includes('ADMIN')){setBackendMessageUnreadCount(0);return undefined;}
    let active=true;
    const refresh=()=>{if(active)refreshBackendMessageUnreadCount();};
    const refreshAfterRealtimeUpdate=()=>{window.setTimeout(refresh,120);};
    const refreshOnFocus=()=>{if(document.visibilityState==='visible')refresh();};
    refresh();
    const intervalId=window.setInterval(refresh,30000);
    window.addEventListener('focus',refreshOnFocus);
    document.addEventListener('visibilitychange',refreshOnFocus);
    window.addEventListener('rg:messaging-message',refreshAfterRealtimeUpdate);
    window.addEventListener('rg:messaging-read',refreshAfterRealtimeUpdate);
    window.addEventListener('rg:messaging-connected',refreshAfterRealtimeUpdate);
    return()=>{active=false;window.clearInterval(intervalId);window.removeEventListener('focus',refreshOnFocus);document.removeEventListener('visibilitychange',refreshOnFocus);window.removeEventListener('rg:messaging-message',refreshAfterRealtimeUpdate);window.removeEventListener('rg:messaging-read',refreshAfterRealtimeUpdate);window.removeEventListener('rg:messaging-connected',refreshAfterRealtimeUpdate);};
  },[backendUser,authSession?.userId,authSession?.roles?.join(','),page]);
  const refreshBackendNotificationCount=async()=>{
    if(!backendUser){setBackendNotificationUnreadCount(0);setBackendNotificationArrival(null);return 0;}
    try{
      const [countResult,recentResult]=await Promise.all([
        api.getNotificationUnreadCount(),
        api.getNotifications({page:0,size:1,unreadOnly:false}),
      ]);
      const count=Math.max(0,Number(countResult?.unreadCount||0));
      setBackendNotificationUnreadCount(count);

      const newest=recentResult?.content?.[0]||null;
      const userId=authSession?.userId;
      if(userId){
        const storageKey=`rg:last-notification:${userId}`;
        let previousMarker=null;
        try{previousMarker=JSON.parse(localStorage.getItem(storageKey)||'null');}catch{previousMarker=null;}
        previousMarker ||= backendNotificationMarkersRef.current[userId] || null;
        const decision=getNotificationArrivalDecision(newest,previousMarker,undefined,count>0);
        if(decision.notification&&page!=='notifications')setBackendNotificationArrival({id:newest.id});
        if(decision.marker&&decision.marker!==previousMarker){
          backendNotificationMarkersRef.current[userId]=decision.marker;
          try{localStorage.setItem(storageKey,JSON.stringify(decision.marker));}catch{/* The in-memory per-user marker still prevents repeated prompts during this session. */}
        }
      }
      return count;
    }catch(error){
      if(error?.status===401||error?.status===403){setBackendNotificationUnreadCount(0);setBackendNotificationArrival(null);}
      return null;
    }
  };
  useEffect(()=>{
    if(!backendUser){setBackendNotificationUnreadCount(0);setBackendNotificationArrival(null);return undefined;}
    refreshBackendNotificationCount();
    const intervalId=window.setInterval(()=>refreshBackendNotificationCount(),45000);
    const refreshOnFocus=()=>{if(document.visibilityState==='visible')refreshBackendNotificationCount();};
    const refreshAfterIncomingMessage=(event)=>{
      if(event.detail?.message && !event.detail.message.ownMessage) refreshBackendNotificationCount();
    };
    window.addEventListener('focus',refreshOnFocus);
    document.addEventListener('visibilitychange',refreshOnFocus);
    window.addEventListener('rg:messaging-message',refreshAfterIncomingMessage);
    return()=>{window.clearInterval(intervalId);window.removeEventListener('focus',refreshOnFocus);document.removeEventListener('visibilitychange',refreshOnFocus);window.removeEventListener('rg:messaging-message',refreshAfterIncomingMessage);};
    // Refresh when the authenticated identity or current page changes; the latest inbox item
    // is compared with a per-user local marker to show each arrival prompt only once.
  },[backendUser,authSession?.userId,page]);
  useEffect(()=>{document.documentElement.dataset.theme=theme;document.documentElement.lang=lang==='bn'?'bn':'en';localStorage.setItem('rc-theme',theme);localStorage.setItem('rc-lang',lang);},[theme,lang]);
  useEffect(()=>{localStorage.setItem('rg-sidebar-collapsed',String(sidebarCollapsed));},[sidebarCollapsed]);
  useEffect(()=>{if(!toast)return;const id=window.setTimeout(()=>setToast(''),3400);return()=>clearTimeout(id);},[toast]);
  useEffect(()=>{if(!backendNotificationArrival)return;const id=window.setTimeout(()=>setBackendNotificationArrival(null),8000);return()=>window.clearTimeout(id);},[backendNotificationArrival?.id]);
  useEffect(()=>{if(page==='notifications')setBackendNotificationArrival(null);},[page]);
  const dismissBackendNotificationArrival=()=>setBackendNotificationArrival(null);

  useEffect(()=>{if(guideState?.role===mode&&guideState.phase==='navigate'&&mode!=='public'&&window.innerWidth<=820)setMobileNavOpen(true);},[guideState?.role,guideState?.phase,guideState?.index,mode]);
  const notify=(msg=t('success'))=>setToast(msg);
  const resetBackendSavedWorkspace=()=>{
    const generation=++backendSavedGenerationRef.current;
    backendSavedMutationVersionRef.current+=1;
    backendSavedActionKeysRef.current=new Set();
    setBackendSavedItems([]);setBackendSavedError('');setBackendSavedLoading(false);setBackendSavedActionKeys(new Set());
    return generation;
  };
  const loadBackendSavedItems=async(generation=backendSavedGenerationRef.current)=>{
    if(generation!==backendSavedGenerationRef.current)return [];
    const mutationVersion=backendSavedMutationVersionRef.current;
    setBackendSavedLoading(true);setBackendSavedError('');
    try{
      const firstPage=await api.getSavedItems({page:0,size:50});
      const allItems=[...(firstPage?.content||[])];
      const totalPages=Math.max(1,Number(firstPage?.totalPages||1));
      for(let pageNumber=1;pageNumber<totalPages;pageNumber++){
        const nextPage=await api.getSavedItems({page:pageNumber,size:50});
        allItems.push(...(nextPage?.content||[]));
      }
      if(generation!==backendSavedGenerationRef.current)return [];
      // A save/remove that completed while pagination was in flight wins over
      // this older snapshot; do not overwrite the newer local state.
      if(mutationVersion===backendSavedMutationVersionRef.current)setBackendSavedItems(allItems);
      return allItems;
    }catch(error){
      if(generation===backendSavedGenerationRef.current)setBackendSavedError(error?.message||'Your saved items could not be loaded.');
      throw error;
    }finally{
      if(generation===backendSavedGenerationRef.current)setBackendSavedLoading(false);
    }
  };
  const toggleBackendSavedItem=async(itemType,itemId)=>{
    const generation=backendSavedGenerationRef.current;
    const actionKey=`${itemType}:${itemId}`;
    if(backendSavedActionKeysRef.current.has(actionKey))return false;
    const existing=backendSavedItems.find((item)=>item.itemType===itemType&&item.itemId===itemId);
    const nextActionKeys=new Set(backendSavedActionKeysRef.current);nextActionKeys.add(actionKey);
    backendSavedActionKeysRef.current=nextActionKeys;setBackendSavedActionKeys(nextActionKeys);
    setBackendSavedError('');
    try{
      let created=null;
      if(existing)await api.deleteSavedItem(existing.id);
      else created=await api.createSavedItem(itemType,itemId);
      if(generation!==backendSavedGenerationRef.current)return false;
      backendSavedMutationVersionRef.current+=1;
      if(existing)setBackendSavedItems((current)=>current.filter((item)=>item.id!==existing.id));
      else setBackendSavedItems((current)=>[created,...current.filter((item)=>!(item.itemType===itemType&&item.itemId===itemId))]);
      return true;
    }catch(error){
      if(generation===backendSavedGenerationRef.current){
        setBackendSavedError(error?.message||'The saved item could not be updated.');
        notify(error?.message||(lang==='bn'?'সংরক্ষিত আইটেম আপডেট করা যায়নি।':'The saved item could not be updated.'));
      }
      return false;
    }finally{
      if(generation===backendSavedGenerationRef.current){
        const next=new Set(backendSavedActionKeysRef.current);next.delete(actionKey);
        backendSavedActionKeysRef.current=next;setBackendSavedActionKeys(next);
      }
    }
  };
  const clearLocalSession=()=>{clearSearchCache();resetBackendSavedWorkspace();setBackendNotificationUnreadCount(0);setBackendMessageUnreadCount(0);clearCsrfToken();sessionStorage.removeItem('research-gate-session');setAuthSession(null);setResearchProfile(null);setAvailability({availabilityTimezone:'Asia/Dhaka',slots:[]});setAffiliations([]);setAffiliationsLoading(false);setAdminQueue({items:[],page:0,size:20,totalElements:0,totalPages:0,hasNext:false});setAdminKnownCases([]);setProfileMissing(false);setProfileDraftName('');setOpportunityProjectDraft(null);setOpportunityCampaignToManage(null);};
  const roleNavigate=(next)=>{
    if(next==='public'){
      clearLocalSession();setMode('public');setAuthView(null);setMobileNavOpen(false);setQuery('');setPage('home');setGuideState(null);return;
    }
    // Only the Faculty prototype is locally previewable; Admin access requires a real backend ADMIN role.
    if(next!=='faculty') return;
    resetBackendSavedWorkspace();
    const demo={kind:'demo',mode:'faculty'};sessionStorage.setItem('research-gate-session',JSON.stringify(demo));setAuthSession(demo);setMode('faculty');setAuthView(null);setMobileNavOpen(false);setQuery('');setPage('dashboard');
    const completed=localStorage.getItem('research-gate-guide-v2-faculty-completed')==='1';setGuideState(completed?null:{role:'faculty',index:0,phase:'welcome',automatic:true});
  };
  const dismissGuide=(role)=>{if(role&&role!=='public')localStorage.setItem(`research-gate-guide-v2-${role}-completed`,'1');setGuideState(null);};
  const restartGuide=(role=mode)=>{setGuideState({role,index:0,phase:'welcome',automatic:false});};
  const rememberAdminCase=(item)=>{
    if(!item?.verificationRecordId)return;
    setAdminKnownCases((current)=>{
      const existing=current.find((entry)=>entry.verificationRecordId===item.verificationRecordId);
      const merged={...(existing||{}),...item};
      return existing?current.map((entry)=>entry.verificationRecordId===item.verificationRecordId?merged:entry):[merged,...current];
    });
  };
  const loadAdminQueue=async(pageNumber=adminQueuePage)=>{
    const requestStartedAt=Date.now();
    const minSkeletonVisibleMs=320;
    setAdminQueueLoading(true);setAdminQueueError('');
    try{
      const result=await api.getAdminAffiliationQueue({page:pageNumber,size:20});
      setAdminQueue(result||{items:[],page:pageNumber,size:20,totalElements:0,totalPages:0,hasNext:false});
      (result?.items||[]).forEach(rememberAdminCase);
      setAdminQueuePage(pageNumber);
      return result;
    }catch(error){
      setAdminQueueError(error?.message||'Could not load the Admin verification queue.');
      if(error?.status===401||error?.status===403)notify(error.message||'Admin authorization is required.');
      throw error;
    }finally{
      const remaining=Math.max(0,minSkeletonVisibleMs-(Date.now()-requestStartedAt));
      if(remaining>0)await new Promise(resolve=>window.setTimeout(resolve,remaining));
      setAdminQueueLoading(false);
    }
  };
  const loadMyAffiliations=async()=>{
    setAffiliationsLoading(true);
    try{const result=await api.getMyAffiliations();setAffiliations(Array.isArray(result)?result:[]);return result||[];}
    catch(error){if(error?.status===401||error?.status===403)throw error;setAffiliations([]);throw error;}
    finally{setAffiliationsLoading(false);}
  };
  const saveProfileVisibility=async(visibility)=>{
    const result=await api.updateMyProfileVisibility(visibility);
    setResearchProfile((current)=>current?{...current,profileVisibility:result?.visibility||visibility}:current);
    notify(lang==='bn'?'Profile visibility আপডেট হয়েছে।':'Profile visibility updated on the backend.');
    return result;
  };
  const submitAdminDecision=async(item,decision,reason)=>{
    const result=await api.decideAdminAffiliationVerification(item.verificationRecordId,decision,reason);
    rememberAdminCase({...item,clientDecision:result?.decision||decision,clientReviewedAt:result?.reviewedAt||new Date().toISOString(),verificationStatus:result?.verificationStatus|| (decision==='APPROVE'?'VERIFIED':'REJECTED')});
    await loadAdminQueue(adminQueuePage).catch(()=>{});
    return result;
  };

  const hydrateBackendWorkspace=async(user,{displayNameHint='',showWelcome=true}={})=>{
    const roles=Array.isArray(user?.roles)?user.roles:[];
    const nextMode=roles.includes('ADMIN')?'admin':roles.includes('FACULTY')?'faculty':'student';
    const session={kind:'backend',mode:nextMode,userId:user.userId,username:user.username,roles};
    const savedGeneration=resetBackendSavedWorkspace();
    sessionStorage.setItem('research-gate-session',JSON.stringify(session));setAuthSession(session);setMode(nextMode);setAuthView(null);setMobileNavOpen(false);setProfileDraftName(displayNameHint||'');

    // An Admin has an operational workspace, not a researcher profile requirement.
    if(nextMode==='admin'){
      setResearchProfile(null);setAvailability({availabilityTimezone:'Asia/Dhaka',slots:[]});setAffiliations([]);setProfileMissing(false);setPage('admin-overview');
      try{await loadAdminQueue(0);}catch(error){
        if(error?.status===401||error?.status===403){clearLocalSession();setMode('public');setPage('home');setAuthView('login');if(showWelcome)notify(lang==='bn'?'Admin session আর বৈধ নয়। আবার লগইন করুন।':'The Admin session is no longer valid. Please sign in again.');return;}
      }
      if(showWelcome)notify(lang==='bn'?'Admin account দিয়ে সফলভাবে লগইন হয়েছে।':'Signed in with your backend Admin account.');
      return;
    }

    let missingProfile=false;
    try{
      const profile=await api.getMyProfile();setResearchProfile(profile);setProfileMissing(false);
    }catch(error){
      if(error?.status===404){setResearchProfile(null);setProfileMissing(true);missingProfile=true;}
      else if(error?.status===401||error?.status===403){clearLocalSession();setMode('public');setPage('home');setAuthView('login');notify(lang==='bn'?'সেশন শেষ হয়েছে। আবার লগইন করুন।':'Your session is no longer valid. Please sign in again.');return;}
      else{setResearchProfile(null);notify(error?.message||'Your researcher profile could not be loaded.');}
    }
    try{const currentAvailability=await api.getMyAvailability();setAvailability(currentAvailability);}
    catch(error){setAvailability({availabilityTimezone:'Asia/Dhaka',slots:[]});if(error?.status===401||error?.status===403){clearLocalSession();setMode('public');setPage('home');setAuthView('login');return;}}
    try{const currentAffiliations=await api.getMyAffiliations();setAffiliations(Array.isArray(currentAffiliations)?currentAffiliations:[]);}
    catch(error){setAffiliations([]);if(error?.status===401||error?.status===403){clearLocalSession();setMode('public');setPage('home');setAuthView('login');return;}}
    await loadBackendSavedItems(savedGeneration).catch(()=>{});
    setPage(missingProfile?'profile':'dashboard');
    if(showWelcome)notify(missingProfile?(lang==='bn'?'Account ready. এখন researcher profile সম্পূর্ণ করুন।':'Account ready. Complete your researcher profile.'):(lang==='bn'?'সফলভাবে লগইন হয়েছে।':'You are signed in to Research Gate.'));
  };
  const handleBackendAuthenticated=async(user,displayNameHint='')=>hydrateBackendWorkspace(user,{displayNameHint,showWelcome:true});
  useEffect(()=>{
    if(!authSession)return;
    if(authSession.kind==='demo'){
      if(authSession.mode==='faculty'){
        setMode('faculty');setPage('dashboard');
      }else{
        // Clear legacy Admin demo sessions from older frontend versions.
        sessionStorage.removeItem('research-gate-session');setAuthSession(null);setMode('public');setPage('home');setAuthView('login');
      }
      setSessionRestoring(false);return;
    }
    if(authSession.kind==='backend'){
      (async()=>{try{await hydrateBackendWorkspace(authSession,{showWelcome:false});}finally{setSessionRestoring(false);}})();
    }
    // Session identity is stored only for UI restoration. The server-side
    // HttpOnly session cookie remains the actual authentication authority.
    // eslint-disable-next-line react-hooks/exhaustive-deps
  },[]);
  const handleSignOut=async()=>{
    const wasBackend=authSession?.kind==='backend';setModal(null);setAuthView(null);
    if(wasBackend){try{await api.logout();}catch{/* Local UI must still leave a stale/expired session. */}}
    roleNavigate('public');notify(lang==='bn'?'আপনি সফলভাবে লগআউট করেছেন।':'You have signed out of Research Gate.');
  };
  const saveResearchProfile=async(payload)=>{
    setProfileSaving(true);
    try{const saved=researchProfile?await api.updateMyProfile(payload):await api.createMyProfile(payload);setResearchProfile(saved);setProfileMissing(false);setProfileDraftName('');setPage('dashboard');notify(lang==='bn'?'গবেষক প্রোফাইল সংরক্ষিত হয়েছে।':'Researcher profile saved to your account.');return saved;}
    catch(error){notify(error?.message||'Could not save your researcher profile.');throw error;}
    finally{setProfileSaving(false);}
  };
  const saveResearchAvailability=async(payload)=>{
    setProfileSaving(true);
    try{const saved=await api.updateMyAvailability(payload);setAvailability(saved);notify(lang==='bn'?'সাপ্তাহিক availability সংরক্ষিত হয়েছে।':'Weekly availability saved.');return saved;}
    catch(error){notify(error?.message||'Could not save availability.');throw error;}
    finally{setProfileSaving(false);}
  };
  const navigate=(next)=>{const protectedPages=['dashboard','profile','matches','projects','requests','messages','feedback','portfolio','saved','notifications','settings','accounts','admin-overview','admin-users','admin-verification','admin-audit','admin-collaboration-audit','admin-opportunities'];if(mode==='public'&&protectedPages.includes(next)){setAuthView('login');return;}if(mode==='admin'&&backendUser&&!['admin-overview','admin-users','admin-verification','admin-audit','admin-collaboration-audit','admin-opportunities','notifications','settings','accounts','dashboard'].includes(next))return;if(String(next).startsWith('admin-')&&(!backendUser||!authSession?.roles?.includes('ADMIN')))return;if(next==='admin-verification'&&backendUser&&isAdmin)loadAdminQueue(adminQueuePage).catch(()=>{});setPage(next);setMobileNavOpen(false);window.scrollTo?.({top:0,behavior:'smooth'});};
  const openMessageConversation=(conversation)=>{setInitialMessageConversation(conversation);navigate('messages');};
  const openSavedItem=async(item)=>{
    if(!item?.itemAvailable)throw new Error(lang==='bn'?'এই আইটেমটি আর উপলব্ধ নেই।':'This saved item is no longer available.');
    try{return item.itemType==='RESEARCHER'?await api.getResearcherDetails(item.itemId):await api.getOpportunityDetails(item.itemId);}
    catch(error){if(error?.status===404||error?.status===403)loadBackendSavedItems().catch(()=>{});throw error;}
  };
  const openBackendNotification=async(item)=>{
    const type=item?.notificationType||'';
    if(type==='NEW_MESSAGE'&&item.resourceId){
      try{const conversation=await api.getMessageConversation(item.resourceId);setInitialMessageConversation(conversation);navigate('messages');}
      catch(error){notify(error?.message||(lang==='bn'?'এই conversation আর খোলা যাচ্ছে না।':'This conversation is no longer available.'));}
      return;
    }
    if(type==='OPPORTUNITY_INVITATION_DECIDED'){navigate('opportunities');return;}
    if(type==='OPPORTUNITY_INVITATION_RECEIVED'||type==='OPPORTUNITY_INVITATION_CANCELLED'){setRequestsInitialTab('invitations');navigate('requests');return;}
    if(type==='APPLICATION_STATUS_CHANGED'){setRequestsInitialTab('sent');navigate('requests');return;}
    if(type==='APPLICATION_SUBMITTED'||type==='APPLICATION_WITHDRAWN'){setRequestsInitialTab('received');navigate('requests');return;}
    if(type.startsWith('OPPORTUNITY_MODERATION_')){navigate('opportunities');return;}
    if(type.startsWith('APPLICATION_')){setRequestsInitialTab('sent');navigate('requests');return;}
    navigate(type.startsWith('PROJECT_INVITATION_')||type.startsWith('PROJECT_')?'projects':type==='AFFILIATION_VERIFICATION_DECIDED'?'profile':'dashboard');
  };
  const handleGuideNavigation=(next)=>{const activeStep=guideState?.role===mode?getGuideSteps(mode,lang)[guideState.index]:null;const isExpectedGuideClick=guideState?.role===mode&&guideState.phase==='navigate'&&activeStep?.page===next;navigate(next);if(isExpectedGuideClick)setGuideState(prev=>prev?{...prev,phase:'explain'}:prev);};
  const openNotifications=()=>{if(backendUser)refreshBackendNotificationCount();handleGuideNavigation('notifications');};
  const startProjectRecruitment=(project)=>{setOpportunityProjectDraft(project);setOpportunityCampaignToManage(null);setPage('opportunities');setMobileNavOpen(false);window.scrollTo?.({top:0,behavior:'smooth'});};
  const manageProjectRecruitment=(campaign)=>{setOpportunityProjectDraft(null);setOpportunityCampaignToManage(campaign);setPage('opportunities');setMobileNavOpen(false);window.scrollTo?.({top:0,behavior:'smooth'});};
  const toggleSaved=(id)=>setSavedIds(prev=>prev.includes(id)?prev.filter(x=>x!==id):[...prev,id]);
  const sendRequest=(r)=>{if(mode==='public'){setAuthView('login');return;}setRequestRows(prev=>[{id:`q-${Date.now()}`,name:r.name,initials:r.initials,color:r.color,title:`Collaborate with ${r.name}`,detail:`${r.department} · ${r.interests[0]}`,message:'I would like to discuss a possible research collaboration.',status:'Pending',direction:'outgoing'},...prev]);setAuditRows(prev=>[{id:`au-${Date.now()}`,action:'Collaboration request created',actor:currentUser.name,target:r.name,time:'Just now',status:'Success'},...prev]);notify(t('requestSent'));};
  const applyToOpportunity=(o)=>{if(mode==='public'){setAuthView('login');return;}setAppliedIds(prev=>prev.includes(o.id)?prev:[...prev,o.id]);setRequestRows(prev=>[{id:`app-${Date.now()}`,name:o.creator,initials:o.creator.split(' ').map(s=>s[0]).slice(0,2).join(''),color:o.color,title:`Application: ${o.title}`,detail:o.department,message:'Application submitted from the opportunity board.',status:'Pending',direction:'outgoing'},...prev]);notify('Application saved in this demo.');};
  const createOpportunity=(e)=>{e.preventDefault();const fd=new FormData(e.currentTarget),title=String(fd.get('title')||'').trim();if(!title){notify('Add a title before publishing.');return;}const item={id:`o-${Date.now()}`,title,creator:currentUser.name,role:mode==='faculty'?'Faculty-led':'Student-led',department:`${currentUser.dept} · Cross-department`,topic:String(fd.get('topic')||'Research'),description:String(fd.get('description')||'A new research collaboration opportunity.'),skills:String(fd.get('skills')||'Research').split(',').map(s=>s.trim()).filter(Boolean).slice(0,4),openings:Number(fd.get('openings')||1),commitment:String(fd.get('commitment')||'4–6 hrs / week'),duration:String(fd.get('duration')||'8 weeks'),stage:'Planning',deadline:String(fd.get('deadline')||'Dec 15, 2026'),status:'Open',fit:82,color:'sage',applicants:0,verified:true,type:'Research project'};setOpportunities(p=>[item,...p]);setActivities(p=>[{id:`act-${Date.now()}`,icon:'file',color:'sage',title:'Opportunity published',detail:title,time:'Just now'},...p]);setModal(null);setPage('opportunities');notify('Opportunity published in the local prototype.');};
  const createProject=(e)=>{e.preventDefault();const fd=new FormData(e.currentTarget),title=String(fd.get('title')||'').trim();if(!title){notify('Add a project title first.');return;}setProjects(p=>[{id:`p-${Date.now()}`,title,lead:currentUser.name,members:1,progress:0,status:'Planning',next:'Agree on roles and deliverables',date:'Not set',color:'sage',deliverables:0,topic:String(fd.get('topic')||'Research')},...p]);setModal(null);setPage('projects');notify('Student-led project created in the prototype.');};
  const submitFeedback=(e)=>{e.preventDefault();setFeedbackRows(p=>p.map(r=>r.id===modal?.data?.id?{...r,status:'Submitted'}:r));setAuditRows(p=>[{id:`au-${Date.now()}`,action:'Feedback submitted',actor:currentUser.name,target:modal?.data?.person||'Collaborator',time:'Just now',status:'Success'},...p]);setModal(null);notify('Feedback submitted privately in the local demo.');};
  const setRequestStatus=(id,status)=>{setRequestRows(p=>p.map(r=>r.id===id?{...r,status}:r));setAuditRows(p=>[{id:`au-${Date.now()}`,action:`Collaboration request ${status.toLowerCase()}`,actor:currentUser.name,target:id,time:'Just now',status:'Success'},...p]);notify(`Request ${status.toLowerCase()}.`);};
  const resolveVerification=(id,status)=>{setVerifications(p=>p.map(v=>v.id===id?{...v,status}:v));setAuditRows(p=>[{id:`au-${Date.now()}`,action:`Affiliation ${status.toLowerCase()}`,actor:currentUser.name,target:id,time:'Just now',status:status==='Approved'?'Success':'Review'},...p]);notify(`Verification ${status.toLowerCase()}.`);};
  const resolveReport=(id,status)=>{setReports(p=>p.map(r=>r.id===id?{...r,status}:r));setAuditRows(p=>[{id:`au-${Date.now()}`,action:`Report ${status.toLowerCase()}`,actor:currentUser.name,target:id,time:'Just now',status:'Review'},...p]);notify(`Report marked ${status.toLowerCase()}.`);};
  const filteredPeople=useMemo(()=>peopleSeed.filter(r=>{if((mode==='student'&&r.id==='r2')||(mode==='faculty'&&r.id==='r1'))return false;const tx=`${r.name} ${r.title} ${r.department} ${r.interests.join(' ')} ${r.skills.join(' ')}`.toLowerCase(),q=query.toLowerCase().trim(),dept=researcherFilter==='All departments'||r.department===researcherFilter||r.department.includes(researcherFilter.replace(' ×','')),role=roleFilter==='All roles'||r.role===roleFilter;return(!q||tx.includes(q))&&dept&&role;}),[query,researcherFilter,roleFilter,mode]);
  const filteredOpps=useMemo(()=>opportunities.filter(o=>{const tx=`${o.title} ${o.description} ${o.creator} ${o.department} ${o.topic} ${o.skills.join(' ')}`.toLowerCase(),q=query.toLowerCase().trim();return(!q||tx.includes(q))&&(oppFilter==='All'||o.status===oppFilter);}),[opportunities,query,oppFilter]);
  const savedPeople=peopleSeed.filter(r=>savedIds.includes(r.id)), savedOpps=opportunities.filter(o=>savedIds.includes(o.id)), unread=notifications.filter(n=>!n.read).length;
  const guideSteps=getGuideSteps(mode,lang);
  const guideTargetPage=guideState?.role===mode&&guideState.phase==='navigate'?guideSteps[guideState.index]?.page:null;
  const showResearcher=(item)=>setModal({type:'researcher-detail',data:item}), showOpportunity=(item)=>setModal({type:'opportunity-detail',data:item});
  const navGroups=isAdmin?[{label:t('administration'),items:[{id:'admin-overview',label:t('overview'),icon:'home'},{id:'admin-users',label:t('users'),icon:'users'},{id:'admin-verification',label:t('verification'),icon:'shield',count:adminQueue.totalElements||null},{id:'admin-audit',label:'Affiliation audit',icon:'clipboard'},{id:'admin-collaboration-audit',label:lang==='bn'?'Collaboration audit':'Collaboration audit',icon:'clipboard'},{id:'admin-opportunities',label:lang==='bn'?'Opportunity moderation':'Opportunity moderation',icon:'book'}]},{label:t('yourSpace'),items:[{id:'notifications',label:t('notifications'),icon:'bell',count:backendNotificationUnreadCount||null},{id:'settings',label:t('settings'),icon:'settings'}]}]:[{label:t('workspace'),items:[{id:'dashboard',label:t('home'),icon:'home'},...(backendUser?[{id:'profile',label:lang==='bn'?'আমার গবেষক প্রোফাইল':'My research profile',icon:'user'}]:[]),{id:'discover',label:t('discover'),icon:'search'},{id:'opportunities',label:t('opportunities'),icon:'book'},{id:'matches',label:t('matches'),icon:'sparkles',count:backendUser?null:'3'}]},{label:t('yourSpace'),items:[{id:'projects',label:t('projects'),icon:'folder'},{id:'requests',label:t('requests'),icon:'users',count:backendUser?null:(requestRows.filter(r=>r.status==='Pending'&&r.direction==='incoming').length||null)},{id:'messages',label:t('messages'),icon:'message',count:backendUser?(backendMessageUnreadCount||null):(messages.filter(m=>m.unread).length||null)},{id:'feedback',label:t('feedback'),icon:'star',count:backendUser?null:feedbackRows.filter(f=>f.status!=='Submitted').length||null},{id:'portfolio',label:t('portfolio'),icon:'file'},{id:'saved',label:t('saved'),icon:'bookmark'}]},{label:t('yourSpace'),items:[{id:'notifications',label:t('notifications'),icon:'bell',count:backendUser?(backendNotificationUnreadCount||null):(unread||null)},{id:'settings',label:t('settings'),icon:'settings'}]}];
  const titles={dashboard:t('dashboard'),profile:lang==='bn'?'আমার গবেষক প্রোফাইল':'My research profile',discover:t('discoverTitle'),opportunities:t('oppTitle'),matches:t('matchesTitle'),projects:t('projectsTitle'),requests:t('requestsTitle'),messages:t('messagesTitle'),feedback:t('feedbackTitle'),portfolio:t('portfolioTitle'),saved:t('savedTitle'),notifications:t('notificationsTitle'),settings:t('settingsTitle'),'admin-overview':t('adminTitle'),'admin-users':t('users'),'admin-verification':t('verification'),'admin-audit':lang==='bn'?'Affiliation audit history':'Affiliation audit history','admin-collaboration-audit':'Collaboration Request Audit History','admin-opportunities':lang==='bn'?'Opportunity moderation':'Opportunity moderation'};
  if(sessionRestoring)return <SessionRestoreSkeleton isAdmin={authSession?.roles?.includes('ADMIN')} theme={theme} collapsed={sidebarCollapsed}/>;
  if(authView)return <AuthScreen type={authView} t={t} lang={lang} setLang={setLang} theme={theme} setTheme={setTheme} setAuthView={setAuthView} onAuthenticated={handleBackendAuthenticated} onDemoAccess={roleNavigate} notify={notify}/>;
  if(mode==='public')return <div className="site-root public-root" data-guide-page={page}><PublicTopbar t={t} lang={lang} setLang={setLang} theme={theme} setTheme={setTheme} page={page} guideTargetPage={guideTargetPage} onSignIn={()=>setAuthView('login')} onSignUp={()=>setAuthView('signup')} onNavigate={handleGuideNavigation}/>{page==='home'?<LandingPage t={t} lang={lang} onNavigate={handleGuideNavigation} onSignUp={()=>setAuthView('signup')} onSignIn={()=>setAuthView('login')} opportunities={opportunities} onShowOpportunity={showOpportunity}/>:page==='discover'?<DiscoverPage t={t} mode={mode} lang={lang} query={query} setQuery={setQuery} people={filteredPeople} researcherFilter={researcherFilter} setResearcherFilter={setResearcherFilter} roleFilter={roleFilter} setRoleFilter={setRoleFilter} savedSearches={savedSearches} setSavedSearches={setSavedSearches} notify={notify} onShow={showResearcher} onConnect={sendRequest} savedIds={savedIds} toggleSaved={toggleSaved}/>:<OpportunitiesPage t={t} mode={mode} lang={lang} query={query} setQuery={setQuery} items={filteredOpps} filter={oppFilter} setFilter={setOppFilter} onShow={showOpportunity} onApply={applyToOpportunity} appliedIds={appliedIds} onCreate={()=>setAuthView('login')} savedIds={savedIds} toggleSaved={toggleSaved}/>}<SiteFooter t={t}/><GuideBot role="public" lang={lang} page={page} guideState={guideState} setGuideState={setGuideState} onNavigate={handleGuideNavigation} onDismiss={dismissGuide}/><Modal modal={modal} setModal={setModal} t={t} lang={lang} mode={mode} onConnect={sendRequest} onApply={applyToOpportunity} appliedIds={appliedIds} savedIds={savedIds} toggleSaved={toggleSaved} createOpportunity={createOpportunity} createProject={createProject} submitFeedback={submitFeedback} notify={notify}/><Toast message={toast}/></div>;
  return <div className={`app-root ${compactMode?'compact-mode':''} ${sidebarCollapsed?'sidebar-is-collapsed':''}`}><BackendMessagingRealtimeBridge enabled={backendUser&&!authSession?.roles?.includes('ADMIN')} userId={authSession?.userId}/><Sidebar t={t} mode={mode} user={currentUser} groups={navGroups} page={page==='accounts'?'settings':page} guideTargetPage={guideTargetPage} navigate={handleGuideNavigation} mobileOpen={mobileNavOpen} closeMobile={()=>setMobileNavOpen(false)} onSignOut={handleSignOut} collapsed={sidebarCollapsed} onToggleCollapsed={()=>setSidebarCollapsed(v=>!v)}/><div className="app-main"><AppTopbar t={t} lang={lang} setLang={setLang} theme={theme} setTheme={setTheme} mode={mode} activePage={page} title={page==='accounts'?(lang==='bn'?'অ্যাকাউন্ট':'Accounts'):titles[page]||page} query={query} setQuery={setQuery} navigate={(to,part='')=>{setAccountSection(part);handleGuideNavigation(to==='dashboard'&&isAdmin?'admin-overview':to);}} email={accountEmail} openThemes={()=>setThemesOpen(true)} onSignOut={handleSignOut} user={currentUser} backendUser={backendUser} unread={backendUser?backendNotificationUnreadCount:unread} openNotifications={openNotifications} openMobile={()=>setMobileNavOpen(true)} notificationArrival={backendNotificationArrival} dismissNotificationArrival={dismissBackendNotificationArrival}/><div className={`demo-strip ${backendUser?'backend-connected-strip':''}`}><span className="demo-dot"/><strong>{backendUser?(isAdmin?'Admin backend session':'Backend connected'):'Faculty demo workspace'}</strong><span className="strip-separator">·</span><span>{backendUser?(isAdmin?'Admin login, searchable Student/Faculty directories, account deactivation/reactivation/pseudonymization, lifecycle audit history, affiliation queue, private ID-card access, approve/reject decisions, opportunity moderation and immutable moderation history use protected backend APIs.': 'Authentication, researcher profile, availability, affiliations, discovery, Opportunities, applications, private Project Workspace, Project team collaboration, Messages and Notifications use protected backend APIs. Feedback and other modules without APIs remain clearly marked prototypes.'):'This faculty role is a local preview with sample data; it is not a real faculty account.'}</span><button onClick={()=>setModal({type:'prototype-info'})}>{t('showDetails')} <Icon name="arrow-up-right" size={13}/></button></div><main className="page-content" key={page} data-guide-page={page}>
    {page==='profile'&&<><ResearcherProfilePage profile={researchProfile} availability={availability} initialDisplayName={profileDraftName} profileMissing={profileMissing} saving={profileSaving} onSaveProfile={saveResearchProfile} onSaveAvailability={saveResearchAvailability} lang={lang}/><StudentAffiliationsPanel affiliations={affiliations} loading={affiliationsLoading} onRefresh={loadMyAffiliations} language={lang}/></>}
    {page==='dashboard'&&(backendUser?<LiveDashboard name={currentUser.name} userId={authSession?.userId} navigate={navigate}/>:<DashboardPage t={t} lang={lang} user={currentUser} mode={mode} navigate={navigate} opportunities={opportunities} projects={projects} onShowResearcher={showResearcher} onShowOpportunity={showOpportunity} onConnect={sendRequest} onApply={applyToOpportunity} savedIds={savedIds} toggleSaved={toggleSaved} activities={activities} requestRows={requestRows}/>)}
    {page==='discover'&& (backendUser?<BackendDiscoveryPage language={lang} savedResearcherIds={backendSavedResearcherIds} savingItemKeys={backendSavedActionKeys} onToggleSavedItem={toggleBackendSavedItem}/>:<DiscoverPage t={t} mode={mode} lang={lang} query={query} setQuery={setQuery} people={filteredPeople} researcherFilter={researcherFilter} setResearcherFilter={setResearcherFilter} roleFilter={roleFilter} setRoleFilter={setRoleFilter} savedSearches={savedSearches} setSavedSearches={setSavedSearches} notify={notify} onShow={showResearcher} onConnect={sendRequest} savedIds={savedIds} toggleSaved={toggleSaved}/>)}
    {page==='opportunities'&&(backendUser?<React.Suspense fallback={<Skeleton variant="opportunities" rows={3} label={lang==='bn'?'Opportunity workspace লোড হচ্ছে…':'Loading Opportunity workspace…'}/>}><BackendOpportunitiesPage affiliations={affiliations} accountRoles={authSession?.roles || []} profile={researchProfile} initialProject={opportunityProjectDraft} onConsumeInitialProject={()=>setOpportunityProjectDraft(null)} initialOpportunity={opportunityCampaignToManage} onConsumeInitialOpportunity={()=>setOpportunityCampaignToManage(null)} onNavigate={navigate} savedOpportunityIds={backendSavedOpportunityIds} savingItemKeys={backendSavedActionKeys} onToggleSavedItem={toggleBackendSavedItem} language={lang}/></React.Suspense>:<OpportunitiesPage t={t} mode={mode} lang={lang} query={query} setQuery={setQuery} items={filteredOpps} filter={oppFilter} setFilter={setOppFilter} onShow={showOpportunity} onApply={applyToOpportunity} appliedIds={appliedIds} onCreate={()=>setModal({type:'create-opportunity'})} savedIds={savedIds} toggleSaved={toggleSaved}/>)}
    {page==='matches'&&(backendUser?<div className="panel" style={{padding:24}}><h2>{titles[page]}</h2><p>{lang==='bn'?'এই অংশের API এখনো তৈরি হয়নি।':'No data yet. This section does not have a backend API.'}</p></div>:<MatchesPage t={t} mode={mode} lang={lang} people={peopleSeed.filter(p=>p.id!==(mode==='faculty'?'r1':'r2')).slice(0,6)} opportunities={opportunities.slice(0,4)} onShow={showResearcher} onConnect={sendRequest} onShowOpportunity={showOpportunity} onApply={applyToOpportunity} appliedIds={appliedIds} savedIds={savedIds} toggleSaved={toggleSaved} onTune={()=>navigate('settings')}/>)}
    {page==='projects'&&(backendUser?<React.Suspense fallback={<Skeleton variant="projects" rows={3} label={lang==='bn'?'Project Workspace লোড হচ্ছে…':'Loading Project Workspace…'}/>}><ResearchProjectsPage affiliations={affiliations} accountRoles={authSession?.roles || []} currentUsername={authSession?.username || ''} currentUserId={authSession?.userId || ''} affiliationsLoading={affiliationsLoading} onRefreshAffiliations={()=>loadMyAffiliations().catch(()=>{})} onNavigate={navigate} onPostOpportunity={startProjectRecruitment} onManageOpportunity={manageProjectRecruitment} onOpenMessage={openMessageConversation} language={lang}/></React.Suspense>:<ProjectsPage t={t} projects={projects} onCreate={()=>setModal({type:'create-project'})} notify={notify}/>)}
    {page==='requests'&&(backendUser?<React.Suspense fallback={<Skeleton variant="requests" rows={3} label={lang==='bn'?'Applications inbox লোড হচ্ছে…':'Loading applications inbox…'}/>}><BackendRequestsPage language={lang} onOpenMessage={openMessageConversation} initialTab={requestsInitialTab}/></React.Suspense>:<RequestsPage t={t} rows={requestRows} onStatus={setRequestStatus} notify={notify}/>)}
    {page==='messages'&&(backendUser&&!isAdmin?<React.Suspense fallback={<Skeleton variant="messages" rows={3} label={lang==='bn'?'Messages লোড হচ্ছে…':'Loading Messages…'}/>}><DirectMessagesView language={lang} currentUserId={authSession?.userId} initialConversation={initialMessageConversation} onNavigate={navigate}/></React.Suspense>:<MessagesPage t={t} messages={messages} setMessages={setMessages} active={activeConversation} setActive={setActiveConversation} draft={messageDraft} setDraft={setMessageDraft} notify={notify}/>)}
    {page==='feedback'&&(backendUser?<div className="panel" style={{padding:24}}><h2>{titles[page]}</h2><p>{lang==='bn'?'এই অংশের API এখনো তৈরি হয়নি।':'No data yet. This section does not have a backend API.'}</p></div>:<FeedbackPage t={t} rows={feedbackRows} onStart={f=>setModal({type:'feedback',data:f})}/>)}
    {page==='portfolio'&&<PortfolioView live={backendUser} profile={backendUser?researchProfile:{fieldsOfInterest:['NLP','Reliable AI'],skills:['Python','FastAPI','Vector Search']}} user={currentUser} demoProjects={projects} notify={notify} verified={affiliations.some((item)=>item.current&&item.verificationStatus==='VERIFIED')} onEdit={()=>backendUser?navigate('profile'):notify('Profile editing is available after sign-in.')} onSettings={()=>navigate('settings')} onOpenProjects={()=>navigate('projects')}/>}
    {page==='saved'&&(backendUser&&!isAdmin?<React.Suspense fallback={<Skeleton variant="saved" rows={3} label={lang==='bn'?'Saved Items লোড হচ্ছে…':'Loading Saved Items…'}/>}><SavedItemsPage items={backendSavedItems} loading={backendSavedLoading} error={backendSavedError} onRetry={()=>loadBackendSavedItems().catch(()=>{})} onRemoveItem={toggleBackendSavedItem} onOpenItem={openSavedItem} onNavigate={navigate} language={lang}/></React.Suspense>:<>{backendUser&&<PrototypePageNotice page={page} language={lang}/>}<SavedPage t={t} lang={lang} mode={mode} people={savedPeople} opportunities={savedOpps} onShow={showResearcher} onShowOpportunity={showOpportunity} toggleSaved={toggleSaved} onNavigate={navigate}/></>)}
    {page==='notifications'&&(backendUser?<BackendNotificationsPage language={lang} onOpenNotification={openBackendNotification} onNavigate={navigate} onUnreadCountChange={setBackendNotificationUnreadCount}/>:<NotificationsPage t={t} rows={notifications} setRows={setNotifications} navigate={navigate}/>) }
    {page==='accounts'&&<AccountsPage profileData={{profile:researchProfile,affiliations,availability,onSaved:saved=>{setResearchProfile(saved);setProfileMissing(false);}}} info={info} setInfo={setInfo} user={currentUser} email={accountEmail} id={accountId} key={accountId} live={backendUser} section={accountSection} setSection={setAccountSection} theme={theme} lang={lang} setLang={setLang} compactMode={compactMode} setCompactMode={setCompactMode} sidebarCollapsed={sidebarCollapsed} setSidebarCollapsed={setSidebarCollapsed} photo={photo} setPhoto={setPhoto} openThemes={()=>setThemesOpen(true)} navigate={navigate} notify={notify}/>}
    {themesOpen&&<ThemeModal theme={theme} setTheme={setTheme} index={paletteIndex} setIndex={setPaletteIndex} onClose={()=>setThemesOpen(false)}/>}
    {page==='settings'&&<SettingsPage t={t} lang={lang} setLang={setLang} theme={theme} setTheme={setTheme} profileVisible={profileVisible} setProfileVisible={setProfileVisible} backendUser={backendUser} isAdmin={isAdmin} profileVisibility={researchProfile?.profileVisibility} affiliationVerified={affiliations.some((item)=>item.current&&item.verificationStatus==='VERIFIED')} onUpdateProfileVisibility={saveProfileVisibility} emailAlerts={emailAlerts} setEmailAlerts={setEmailAlerts} matchAlerts={matchAlerts} setMatchAlerts={setMatchAlerts} projectReminders={projectReminders} setProjectReminders={setProjectReminders} compactMode={compactMode} setCompactMode={setCompactMode} notify={notify}/>}
    {page==='admin-overview'&&<AdminControlCenter queue={adminQueue} loading={adminQueueLoading} error={adminQueueError} onNavigate={navigate} adminUsername={authSession?.username} language={lang}/>}
    {page==='admin-users'&&<AdminAccountLifecyclePage language={lang}/>}
    {page==='admin-verification'&&<AdminVerificationBackend queue={adminQueue} loading={adminQueueLoading} error={adminQueueError} page={adminQueuePage} onPage={(nextPage)=>loadAdminQueue(nextPage).catch(()=>{})} onRefresh={()=>loadAdminQueue(adminQueuePage).catch(()=>{})} onDecision={submitAdminDecision} onKnownCase={rememberAdminCase} language={lang}/>}
    {page==='admin-audit'&&<AdminAuditBackend cases={adminKnownCases} language={lang} onNavigate={navigate}/>}
    {page==='admin-collaboration-audit'&&<AdminCollaborationRequestAuditPage language={lang}/>}
    {page==='admin-opportunities'&&<AdminOpportunityModerationPage language={lang}/>}
    <footer className="page-footer"><span>Research Gate · DIU <i>· Prototype v1.0</i></span><span><Icon name="shield" size={13}/> Private by default · Built for research collaboration</span></footer>
    </main></div><Modal modal={modal} setModal={setModal} t={t} lang={lang} mode={mode} onConnect={sendRequest} onApply={applyToOpportunity} appliedIds={appliedIds} savedIds={savedIds} toggleSaved={toggleSaved} createOpportunity={createOpportunity} createProject={createProject} submitFeedback={submitFeedback} notify={notify}/><Toast message={toast}/><GuideBot role={mode} lang={lang} page={page} guideState={guideState} setGuideState={setGuideState} onNavigate={navigate} onDismiss={dismissGuide}/></div>;
}

function PublicTopbar({t,lang,setLang,theme,setTheme,page='home',guideTargetPage,onSignIn,onSignUp,onNavigate}) {
  const goToSection=(section)=>{
    if(page!=='home'){
      onNavigate('home');
      window.setTimeout(()=>document.getElementById(section)?.scrollIntoView({behavior:'smooth',block:'start'}),100);
      return;
    }
    document.getElementById(section)?.scrollIntoView({behavior:'smooth',block:'start'});
  };
  return <header className="rc-nav-shell">
    <div className="rc-nav-inner">
      <nav className="rc-nav-links rc-nav-links-left" aria-label={lang==='bn'?'প্রধান নেভিগেশন':'Main navigation'}>
        <button className={`rc-nav-link ${page==='home'?'active':''} ${guideTargetPage==='home'?'guide-nav-highlight':''}`} data-guide-nav="home" onClick={()=>onNavigate('home')}>{lang==='bn'?'হোম':'Home'}</button>
        <button className={`rc-nav-link ${page==='discover'?'active':''} ${guideTargetPage==='discover'?'guide-nav-highlight':''}`} data-guide-nav="discover" onClick={()=>onNavigate('discover')}>{lang==='bn'?'গবেষক':'Discover'}</button>
        <button className={`rc-nav-link ${page==='opportunities'?'active':''} ${guideTargetPage==='opportunities'?'guide-nav-highlight':''}`} data-guide-nav="opportunities" onClick={()=>onNavigate('opportunities')}>{lang==='bn'?'সুযোগ':'Opportunities'}</button>
      </nav>

      <button className="rc-brand-lockup" onClick={()=>onNavigate('home')} aria-label="Research Gate home">
        <span className="rc-brand-symbol"><Icon name="network" size={22}/></span>
        <span className="rc-brand-wordmark"><strong>Research Gate</strong><small>DIU · RESEARCH NETWORK</small></span>
      </button>

      <div className="rc-nav-actions">
        <button className="rc-nav-link rc-nav-learn" onClick={()=>goToSection('how-it-works')}>{lang==='bn'?'যেভাবে কাজ করে':'How it works'}</button>
        <button className="rc-nav-link rc-nav-recruit" onClick={()=>goToSection('why-research-connect')}>{lang==='bn'?'কেন গুরুত্বপূর্ণ':'Why it matters'}</button>
        <button className="rc-nav-tool" aria-label={theme==='light'?'Switch to dark mode':'Switch to light mode'} title={theme==='light'?'Dark mode':'Light mode'} onClick={event=>applyThemeWithRipple(theme==='light'?'dark':'light',setTheme,event)}><Icon name={theme==='light'?'moon':'sun'} size={16}/></button><NightLight className="rc-nav-tool" lang={lang}/>
        <button className="rc-nav-tool rc-lang-tool" aria-label={lang==='en'?'Switch language to Bengali':'Switch language to English'} onClick={()=>setLang(lang==='en'?'bn':'en')}>{lang==='en'?'বাং':'EN'}</button>
        <button className="rc-nav-signin" onClick={onSignIn}>{t('signIn')}</button>
        <Button arrow="right" className="rc-nav-cta" onClick={onSignUp}>{lang==='bn'?'শুরু করুন':'Get started'}</Button>
      </div>
    </div>
  </header>;
}

const researchDomains = [
  {code:'AI',label:'Artificial intelligence'},
  {code:'CV',label:'Computer vision'},
  {code:'BIO',label:'Biomedical research'},
  {code:'NLP',label:'Language technology'},
  {code:'DS',label:'Data science'},
  {code:'HCI',label:'Human-computer interaction'},
  {code:'ROB',label:'Robotics'},
  {code:'CL',label:'Climate research'},
  {code:'SEC',label:'Cybersecurity'},
  {code:'AI',label:'Artificial intelligence'}
];

function ResearchDomainMarquee() {
  return <div className="rc-domain-marquee" aria-label="Research areas across the DIU community">
    <div className="rc-marquee-fade rc-marquee-fade-left"/>
    <div className="rc-marquee-fade rc-marquee-fade-right"/>
    <div className="rc-marquee-track">
      {[0,1].map(copy=><div className="rc-marquee-group" key={copy} aria-hidden={copy===1}>
        {researchDomains.map((domain,index)=><div className="rc-domain-item" key={`${copy}-${domain.code}-${index}`} title={domain.label}>
          <span className={`rc-domain-orb rc-domain-orb-${index%5}`}>{domain.code}</span>
          <small>{domain.label}</small>
        </div>)}
      </div>)}
    </div>
  </div>;
}

function LandingPage({t,lang='en',onNavigate,onSignUp,onSignIn,opportunities,onShowOpportunity}) {
  useEffect(()=>{
    const nodes=[...document.querySelectorAll('.rc-reveal')];
    if(!nodes.length) return undefined;
    if(!('IntersectionObserver' in window)){
      nodes.forEach(node=>node.classList.add('is-visible'));
      return undefined;
    }
    const observer=new IntersectionObserver(entries=>{
      entries.forEach(entry=>{
        if(entry.isIntersecting){entry.target.classList.add('is-visible');observer.unobserve(entry.target);}
      });
    },{threshold:.12,rootMargin:'0px 0px -40px 0px'});
    nodes.forEach(node=>observer.observe(node));
    return ()=>observer.disconnect();
  },[]);

  useEffect(()=>{
    const glow=e=>{const card=e.target.closest?.('.step-card,.trust-points>div');if(!card)return;const r=card.getBoundingClientRect();card.style.setProperty('--px',`${e.clientX-r.left}px`);card.style.setProperty('--py',`${e.clientY-r.top}px`);};
    document.addEventListener('pointermove',glow);
    return ()=>document.removeEventListener('pointermove',glow);
  },[]);

  return <main className="rc-landing">
    <section className="rc-hero" aria-labelledby="rc-hero-title">
      <HeroMotion/>
      <div className="rc-hero-atmosphere" aria-hidden="true">
        <span className="rc-aurora rc-aurora-left"/>
        <span className="rc-aurora rc-aurora-center"/>
        <span className="rc-aurora rc-aurora-right"/>
        <span className="rc-hero-grain"/>
      </div>
      <div className="rc-hero-content">
        <div className="rc-hero-copy">
          <div className="rc-hero-kicker rc-entrance rc-delay-1"><i/> {lang==='bn'?'গবেষণার জন্য তৈরি':'A better way to find your research people'}</div>
          <h1 id="rc-hero-title" className="rc-hero-title rc-entrance rc-delay-2">
            {lang==='bn'?<>গবেষণার পরবর্তী ধাপ<br/><span>শুরু হোক একসাথে।</span></>:<>Research moves<br/><span>further together.</span></>}
          </h1>
          <p className="rc-hero-description rc-entrance rc-delay-3">
            {lang==='bn'
              ?'আপনার গবেষণার আগ্রহ, দক্ষতা ও লক্ষ্যকে সঠিক মানুষের সঙ্গে যুক্ত করুন। বিভাগ পেরিয়ে সহযোগী খুঁজুন, সুযোগ আবিষ্কার করুন এবং একসাথে কাজ এগিয়ে নিন।'
              :'Bring your research interests, skills and goals into one connected space. Find people who complement your work, discover opportunities and move good questions forward together.'}
          </p>
          <div className="rc-hero-actions rc-entrance rc-delay-4">
            <Button arrow="right" className="rc-hero-primary" size="lg" onClick={()=>onNavigate('discover')}>{lang==='bn'?'গবেষক খুঁজুন':'Explore the network'}</Button>
            <Button icon="user-plus" className="rc-hero-secondary" size="lg" variant="outline" onClick={onSignUp}>{lang==='bn'?'যোগ দিন':'Create your profile'}</Button>
          </div>
          <div className="rc-hero-proof rc-entrance rc-delay-5">
            <span className="rc-proof-pulse"/><span>{lang==='bn'?'শিক্ষার্থী ও শিক্ষক · আন্তঃবিভাগীয় সহযোগিতা':'A research community for students and faculty'}</span>
          </div>
        </div>

        <Hero3D onNavigate={onNavigate}/>

        <ResearchDomainMarquee/>
      </div>
      <div className="rc-scroll-cue"><span>{lang==='bn'?'আরও জানুন':'SCROLL TO EXPLORE'}</span><i>↓</i></div>
      <div className="rc-hero-edge-mark" aria-hidden="true">RG<span>·</span></div>
    </section>

    <ThreadHero lang={lang} onNavigate={onNavigate} onSignUp={onSignUp}/>

    <section className="rc-manifesto rc-reveal" id="rc-manifesto">
      <div className="rc-manifesto-copy">
        <h2>{lang==='bn'?<>ভালো গবেষণা শুরু হয়<br/><span>সঠিক সহযোগিতা থেকে।</span></>:<>Good research is not hidden<br/><span>behind a directory.</span></>}</h2>
        <div className="rc-manifesto-actions">
          <button onClick={()=>onNavigate('discover')}>{lang==='bn'?'কমিউনিটি দেখুন':'Explore the community'} <Icon name="arrow-up-right" size={16}/></button>
          <button onClick={()=>onNavigate('opportunities')}>{lang==='bn'?'গবেষণার সুযোগ':'Browse opportunities'} <Icon name="arrow-up-right" size={16}/></button>
        </div>
      </div>
      <Manifesto3D/>
    </section>

    <FeatureOrbit lang={lang} Icon={Icon} onNavigate={onNavigate} onSignUp={onSignUp}/>

    <section className="home-section rc-home-section rc-reveal" id="how-it-works">
      <div className="section-heading">
        <h2>{t('howItWorks')}</h2>
      </div>
      <div className="step-grid"><StepCard number="01" icon="search" title={t('step1')} text={t('step1Text')}/><StepCard number="02" icon="network" title={t('step2')} text={t('step2Text')}/><StepCard number="03" icon="check-circle" title={t('step3')} text={t('step3Text')}/></div>
    </section>

    <section className="featured-section rc-featured-section rc-reveal">
      <div className="section-heading section-heading-row"><div><h2>{t('featured')}</h2></div><Button arrow="right" variant="outline" onClick={()=>onNavigate('opportunities')}>{t('viewAll')}</Button></div>
      <div className="featured-grid">{opportunities.slice(0,3).map(o=><OpportunityCard key={o.id} item={o} mode="student" t={t} lang={lang} onShow={onShowOpportunity} compact/>)}</div>
    </section>

    <section className="trust-section rc-trust-section rc-reveal" id="why-research-connect">
      <div className="trust-copy"><h2>{t('moreThanDirectory')}</h2><div className="trust-points"><div><Icon name="check-circle"/><span><b>Explainable recommendations</b><small>See why a person or opportunity may fit.</small></span></div><div><Icon name="shield"/><span><b>Verified collaboration</b><small>Feedback is tied to real project participation.</small></span></div><div><Icon name="users"/><span><b>Research is a team effort</b><small>Student-led and interdisciplinary projects are welcome.</small></span></div></div><Button arrow="right" onClick={onSignUp}>{t('getStarted')}</Button></div>
    </section>

    <section className="closing-cta rc-closing-cta rc-reveal"><div><span className="cta-mark"><Icon name="network" size={24}/></span><h2>Good research is rarely a solo effort.</h2></div><Button arrow="right" size="lg" onClick={onSignUp}>{t('getStarted')}</Button></section>
  </main>;
}
function StepCard({number,icon,title,text}) { return <article className="step-card"><span className="step-number">{number}</span><div className="step-icon"><Icon name={icon} size={22}/></div><h3>{title}</h3><p>{text}</p><span className="step-line"/></article>; }
function SiteFooter({t}) { return <footer className="site-footer"><div className="footer-brand"><span className="brand-mark"><Icon name="network"/></span><span><strong>Research Gate</strong><small>DIU Research Collaboration Network</small></span></div><div><a href="#how-it-works">How it works</a><span>·</span><a href="#privacy">Privacy by design</a></div></footer>; }
function Sidebar({t,mode,user,groups,page,guideTargetPage,navigate,mobileOpen,closeMobile,onSignOut,collapsed=false,onToggleCollapsed}) {
  const [hoverTooltip,setHoverTooltip]=useState(null);
  const scrollRef=useRef(null);
  const activeNavRef=useRef(null);
  const [selectionStyle,setSelectionStyle]=useState({opacity:0,transform:'translate3d(0,0,0)',width:0,height:0});
  useLayoutEffect(()=>{
    const scroll=scrollRef.current;
    const active=activeNavRef.current;
    if(!scroll||!active)return;
    const update=()=>{
      const scrollRect=scroll.getBoundingClientRect();
      const activeRect=active.getBoundingClientRect();
      setSelectionStyle({
        opacity:1,
        width:activeRect.width,
        height:activeRect.height,
        transform:`translate3d(${activeRect.left-scrollRect.left+scroll.scrollLeft}px,${activeRect.top-scrollRect.top+scroll.scrollTop}px,0)`
      });
    };
    update();
    scroll.addEventListener('scroll',update,{passive:true});
    window.addEventListener('resize',update);
    const observer=typeof ResizeObserver!=='undefined'?new ResizeObserver(update):null;
    observer?.observe(scroll);
    observer?.observe(active);
    return()=>{scroll.removeEventListener('scroll',update);window.removeEventListener('resize',update);observer?.disconnect();};
  },[page,groups,collapsed,mobileOpen]);
  const showTooltip=(event,label)=>{if(!collapsed||mobileOpen)return;const rect=event.currentTarget.getBoundingClientRect();setHoverTooltip({label,top:rect.top+rect.height/2});};
  return <><div className={`sidebar-backdrop ${mobileOpen?'show':''}`} onClick={closeMobile}/><aside className={`sidebar ${mobileOpen?'mobile-open':''} ${collapsed?'is-collapsed':''}`}>
    <div className="sidebar-brand-row">
      <button className="sidebar-brand" onClick={()=>navigate(mode==='admin'?'admin-overview':'dashboard')} aria-label="Research Gate home">
        <span className="brand-mark"><Icon name="network" size={20}/></span>
        <span><strong>Research Gate</strong><small>DIU RESEARCH COLLABORATION NETWORK</small></span>
      </button>
      <button className="sidebar-collapse-toggle" onClick={onToggleCollapsed} aria-label={collapsed?'Expand sidebar':'Collapse sidebar'} aria-expanded={!collapsed} aria-controls="research-gate-sidebar-navigation" title={collapsed?'Expand sidebar':'Collapse sidebar'}>
        <Icon name="arrow-left" size={16}/>
      </button>
    </div>
    <div className="workspace-chip" title={mode==='admin'?'Operations console':'Research workspace'}><span className="workspace-dot"/><span>{mode==='admin'?'Operations console':'Research workspace'}</span><Icon name="chevron-down" size={13}/></div>
    <div className="sidebar-scroll" id="research-gate-sidebar-navigation" ref={scrollRef}><div className="sidebar-selection-indicator" aria-hidden="true" style={selectionStyle}/>{groups.map((g,idx)=><div className="nav-group" key={g.label+idx}><div className="nav-label">{g.label}</div>{g.items.map(item=><button key={item.id} ref={page===item.id?activeNavRef:null} className={`nav-item ${page===item.id?'active':''} ${guideTargetPage===item.id?'guide-nav-highlight':''}`} data-guide-nav={item.id} aria-label={item.label} aria-current={page===item.id?'page':undefined} onMouseEnter={event=>showTooltip(event,item.label)} onMouseLeave={()=>setHoverTooltip(null)} onFocus={event=>showTooltip(event,item.label)} onBlur={()=>setHoverTooltip(null)} onClick={()=>{navigate(item.id);closeMobile();}}><Icon name={item.icon} size={18}/><span className="nav-item-label">{item.label}</span>{item.count&&<span className="nav-count">{item.count}</span>}</button>)}</div>)}{mode!=='admin'&&<div className="sidebar-tip"><div className="tip-icon"><Icon name="sparkles"/></div><b>Make your profile work harder</b><p>Add skills and availability for more useful research matches.</p><button onClick={()=>navigate('portfolio')}>Improve profile <Icon name="arrow-right" size={14}/></button></div>}</div>
    <div className="sidebar-bottom"><div className="sidebar-user">{user.photo?<Photo user={user}/>:<Avatar initials={user.initials} color={user.color} size="md" verified={mode==='faculty'}/>}<div><b>{user.name}</b><small>{user.role}</small></div><button className="icon-button small" onClick={()=>navigate('settings')} aria-label="Settings" title="Settings"><Icon name="settings" size={16}/></button></div><button className="sign-out-button" onClick={onSignOut} title={t('signOut')}><Icon name="logout" size={16}/><span>{t('signOut')}</span></button></div>
  </aside>{collapsed&&!mobileOpen&&hoverTooltip&&<div className="sidebar-hover-tooltip" style={{top:hoverTooltip.top}} role="tooltip">{hoverTooltip.label}</div>}</>;
}
function AppTopbar({t,lang,setLang,theme,setTheme,mode,activePage,title,query,setQuery,navigate,user,backendUser=false,unread,openNotifications,openMobile,notificationArrival,dismissNotificationArrival,email,openThemes,onSignOut}) {
  const quickItems=mode==='admin' ? [
    {id:'admin-overview',label:t('overview'),icon:'home'},
    {id:'admin-verification',label:t('verification'),icon:'shield'},
    {id:'admin-audit',label:'Affiliation audit',icon:'clipboard'},
    {id:'admin-collaboration-audit',label:'Collaboration audit',icon:'clipboard'},
    {id:'admin-opportunities',label:'Opportunity moderation',icon:'book'}
  ] : [
    {id:'discover',label:t('discover'),icon:'search'},
    {id:'opportunities',label:t('opportunities'),icon:'book'},
    {id:'projects',label:t('projects'),icon:'folder'},
    {id:'requests',label:t('requests'),icon:'users'}
  ];
  return <header className="app-topbar">
    <button className="icon-button menu-trigger" aria-label="Open menu" onClick={openMobile}><Icon name="menu"/></button>
    <div className="breadcrumbs"><span>{mode==='admin'?(lang==='bn'?'অ্যাডমিন':'Admin'):(lang==='bn'?'ওয়ার্কস্পেস':'Workspace')}</span><Icon name="chevron-down" size={13}/><b>{title}</b></div>
    <nav className="workspace-quicklinks" aria-label={lang==='bn'?'দ্রুত নেভিগেশন':'Quick access'}>
      {quickItems.map(item=><button key={item.id} className={activePage===item.id?'active':''} data-guide-nav={item.id} aria-current={activePage===item.id?'page':undefined} onClick={()=>navigate(item.id)}><Icon name={item.icon} size={14}/><span>{item.label}</span></button>)}
    </nav>
    <div className="topbar-actions">
      {mode!=='admin'&&(backendUser?<LiveSearch className="top-search" kinds={['projects','opportunities']} value={query} onChange={setQuery} aria-label="Search projects and opportunities" placeholder={lang==='bn'?'প্রজেক্ট ও সুযোগ খুঁজুন…':'Search projects, opportunities…'} onPick={row=>{setQuery('');navigate(row.kind);openSearch(row.kind,row.title);}}>{<Icon name="search" size={17}/>}{<kbd>⌘ K</kbd>}</LiveSearch>:<label className="top-search"><Icon name="search" size={17}/><input aria-label={t('search')} value={query} onChange={e=>{setQuery(e.target.value);if(e.target.value.trim())navigate('discover');}} placeholder={t('search')}/>{query?<button type="button" className="ui-search-clear" aria-label="Clear search" onClick={()=>setQuery('')}><Icon name="x" size={14}/></button>:<kbd>⌘ K</kbd>}</label>)}
      <button className="language-button" aria-label={lang==='en'?'Switch language to Bengali':'Switch language to English'} onClick={()=>setLang(lang==='en'?'bn':'en')}><Icon name="globe" size={15}/><span>{lang==='en'?'বাংলা':'English'}</span></button>
      <button className="nav-icon-control" aria-label={theme==='light'?'Switch to dark mode':'Switch to light mode'} onClick={event=>applyThemeWithRipple(theme==='light'?'dark':'light',setTheme,event)}><Icon name={theme==='light'?'moon':'sun'} size={17}/></button><NightLight className="nav-icon-control" lang={lang}/>
      {(mode!=='admin'||backendUser)&&<div className="notification-bell-anchor">
        <button className="icon-button notify-button" aria-label={`${t('notifications')} (${unread})`} aria-current={activePage==='notifications'?'page':undefined} onClick={()=>{dismissNotificationArrival?.();openNotifications();}}>
          <Icon name="bell"/>{unread>0&&<i>{unread>99?'99+':unread}</i>}
        </button>
        {backendUser&&notificationArrival&&<div className="notification-arrival-popover" role="status" aria-live="polite">
          <span className="notification-arrival-icon"><Icon name="bell" size={16}/></span>
          <div className="notification-arrival-copy">
            <strong>{lang==='bn'?'আপনার জন্য নতুন নোটিফিকেশন এসেছে':'You have a new notification'}</strong>
            <p>{lang==='bn'?'সর্বশেষ আপডেট দেখতে আপনার নোটিফিকেশন ইনবক্স খুলুন।':'Open your notification inbox to see the latest update.'}</p>
            <button type="button" onClick={()=>{dismissNotificationArrival?.();openNotifications();}}>{lang==='bn'?'নোটিফিকেশন দেখুন':'View notification'}</button>
          </div>
          <button type="button" className="notification-arrival-close" aria-label={lang==='bn'?'বন্ধ করুন':'Dismiss notification message'} onClick={dismissNotificationArrival}>×</button>
        </div>}
      </div>}
      <ProfileMenu Icon={Icon} user={user} email={email} theme={theme} setTheme={setTheme} navigate={navigate} openThemes={openThemes} onSignOut={onSignOut}/>
    </div>
  </header>;
}
function PageHeader({eyebrow,title,description,children}) { return <div className="page-header"><div><div className="eyebrow">{eyebrow||'RESEARCH GATE'}</div><h1>{title}</h1><p>{description}</p></div>{children&&<div className="page-header-actions">{children}</div>}</div>; }
function StatCard({icon,label,value,change,tone='sage',indicator,indicatorColor}) {
  const heights=[36,64,48,82,56,72,42,90,60,76];
  const mix=[RG_CHART_COLORS.violet,RG_CHART_COLORS.slate,RG_CHART_COLORS.orange,RG_CHART_COLORS.green,RG_CHART_COLORS.red];
  return <article className="stat-card">
    <div className={`stat-icon tone-${tone}`}><Icon name={icon} size={19}/></div>
    <div className="stat-copy"><span>{label}</span><strong><AnimatedNumber value={value}/></strong>{change&&<small><Icon name="trending" size={13}/>{change}</small>}</div>
    {indicator?<span className={`stat-micro-visual micro-${indicator}`} style={{'--micro-color':indicatorColor||RG_CHART_COLORS.violet}} aria-hidden="true">
      {indicator==='bars'&&heights.slice(0,10).map((height,index)=><i key={index} style={{height:`${height}%`}}/>)}
      {indicator==='line'&&<i/>}
      {indicator==='ring'&&<i/>}
      {indicator==='mix'&&mix.map((color,index)=><i key={index} style={{'--micro-bar-color':color,height:`${[86,48,68,34,20][index]}%`}}/>)}
      {indicator==='single'&&<i/>}
    </span>:<Icon name="arrow-up-right" size={17} className="stat-corner"/>}
  </article>;
}
const RG_CHART_COLORS = {
  violet:'#d4d4d8', slate:'#98A3B4', red:'#F04462', orange:'#F59E0B',
  green:'#10B981', cyan:'#16A6E0', blue:'#4F6DFA', magenta:'#d4d4d8'
};
function DonutChart({data=[],centerValue='0',centerLabel='items',size=190}) {
  const total=data.reduce((sum,item)=>sum+Math.max(0,Number(item.value)||0),0);
  const radius=62, circumference=2*Math.PI*radius, gap=3;
  let offset=0;
  const arcs=data.filter(item=>Number(item.value)>0).map((item,index)=>{
    const length=(Number(item.value)/Math.max(total,1))*circumference;
    const visible=Math.max(0,length-gap);
    const arc={...item,key:`${item.label}-${index}`,dash:`${visible} ${circumference-visible}`,visible,circumference,offset:-offset};
    offset+=length;
    return arc;
  });
  return <div className="rg-donut-wrap" style={{width:size,height:size}}>
    <svg viewBox="0 0 176 176" role="img" aria-label={`${centerValue} ${centerLabel}`}>
      <circle cx="88" cy="88" r={radius} fill="none" stroke="rgba(255,255,255,.075)" strokeWidth="17"/>
      <g transform="rotate(-90 88 88)">{arcs.map(item=><circle key={item.key} cx="88" cy="88" r={radius} fill="none" stroke={item.color} strokeWidth="17" strokeLinecap="round" strokeDasharray={item.dash} strokeDashoffset={item.offset} style={{'--rc-arc-length':item.visible,'--rc-arc-circumference':circumference}} className="rg-donut-segment"/>)}</g>
      <text x="88" y="82" textAnchor="middle" className="rg-donut-value"><AnimatedNumber asSvgTspan value={centerValue}/></text>
      <text x="88" y="101" textAnchor="middle" className="rg-donut-label">{centerLabel}</text>
    </svg>
  </div>;
}
function ChartLegend({items=[]}) {
  return <div className="rg-chart-legend">{items.map(item=><span key={item.label}><i style={{'--legend-color':item.color}}/>{item.label}<b><AnimatedNumber value={item.value}/></b></span>)}</div>;
}
function DonutAnalyticsPanel({title,subtitle,data,centerValue,centerLabel,footnote,sourceLabel='Sample'}) {
  return <section className="panel rg-analytics-panel rg-donut-panel">
    <div className="rg-analytics-heading"><div><span className="eyebrow">ANALYTICS</span><h2>{title}</h2><p>{subtitle}</p></div><span className={`rg-sample-tag ${sourceLabel==='Live'?'rg-live-tag':''}`}>{sourceLabel}</span></div>
    <div className="rg-donut-content"><DonutChart data={data} centerValue={centerValue} centerLabel={centerLabel} size={216}/><ChartLegend items={data}/></div>
    {footnote&&<small className="rg-chart-footnote">{footnote}</small>}
  </section>;
}
function VerticalBarsPanel({title,subtitle,items,footnote}) {
  const max=Math.max(1,...items.map(item=>Number(item.value)||0));
  return <section className="panel rg-analytics-panel rg-bars-panel">
    <div className="rg-analytics-heading"><div><span className="eyebrow">ANALYTICS</span><h2>{title}</h2><p>{subtitle}</p></div><span className="rg-sample-tag">Sample</span></div>
    <div className="rg-vertical-chart" role="img" aria-label={items.map(item=>`${item.label}: ${item.value}`).join(', ')}>
      <div className="rg-vertical-grid"><i/><i/><i/><i/></div>
      {items.map(item=><div className="rg-vertical-bar-item" key={item.label}><b><AnimatedNumber value={item.value}/></b><div className="rg-vertical-bar-track"><AnimatedProgress value={Math.max(3,(Number(item.value)||0)/max*100)} vertical style={{background:item.color}}/></div><span>{item.shortLabel||item.label}</span></div>)}
    </div>
    {footnote&&<small className="rg-chart-footnote">{footnote}</small>}
  </section>;
}
function HorizontalBarsPanel({title,subtitle,items,footnote}) {
  const max=Math.max(1,...items.map(item=>Number(item.value)||0));
  return <section className="panel rg-analytics-panel rg-horizontal-bars-panel">
    <div className="rg-analytics-heading"><div><span className="eyebrow">ANALYTICS</span><h2>{title}</h2><p>{subtitle}</p></div><span className="rg-sample-tag">Sample</span></div>
    <div className="rg-horizontal-bars">{items.map(item=><div className="rg-horizontal-bar-item" key={item.label}><div><span><i style={{background:item.color}}/>{item.label}</span><b><AnimatedNumber value={item.value}/></b></div><div className="rg-horizontal-track"><AnimatedProgress value={Math.max(0,(Number(item.value)||0)/max*100)} style={{background:item.color}}/></div></div>)}</div>
    {footnote&&<small className="rg-chart-footnote">{footnote}</small>}
  </section>;
}
function OngoingProjectsPanel({projects,navigate}) {
  return <section className="panel rg-analytics-panel rg-ongoing-panel">
    <div className="rg-analytics-heading"><div><span className="eyebrow">YOUR WORKSPACE</span><h2>Ongoing projects</h2><p>Progress across your current research work.</p></div><button className="text-action" onClick={()=>navigate('projects')}>View all <Icon name="arrow-right" size={14}/></button></div>
    {projects.length?<div className="rg-ongoing-list">{projects.slice(0,3).map(project=><div className="rg-ongoing-item" key={project.id}><div className="rg-ongoing-title"><span><b>{project.title}</b><small>{project.topic||project.lead}</small></span><strong><AnimatedNumber value={project.progress} suffix="%"/></strong></div><div className="rg-ongoing-track"><AnimatedProgress value={Math.max(0,Math.min(100,project.progress||0))}/></div><div className="rg-ongoing-meta"><span>{project.status}</span><span>{project.members} members</span></div></div>)}</div>:<EmptyResults title="No active projects" description="Projects you join will appear here." action={()=>navigate('opportunities')} actionText="Explore opportunities"/>}
    <small className="rg-chart-footnote">Project records are prototype data until the workspace API is available.</small>
  </section>;
}
function SectionTitle({title,caption,action,actionText}) { return <div className="section-title"><div><h2>{title}</h2>{caption&&<p>{caption}</p>}</div>{action&&<button onClick={action} className="text-action">{actionText||'View all'} <Icon name="arrow-right" size={15}/></button>}</div>; }
function ActivityRow({item}) { return <div className="activity-row"><span className={`activity-icon tone-${item.color||'sage'}`}><Icon name={item.icon||'check'} size={16}/></span><span className="activity-copy"><b>{item.title}</b><small>{item.detail}</small></span><time>{item.time}</time></div>; }
function EmptyResults({title='Nothing here yet',description='Try changing your filters or check back later.',action,actionText='Explore'}) { return <div className="empty-state"><span className="empty-icon"><Icon name="search" size={23}/></span><h3>{title}</h3><p>{description}</p>{action&&<Button arrow="right" variant="outline" onClick={action}>{actionText}</Button>}</div>; }
function DashboardPage({t,lang='en',user,mode,navigate,opportunities,projects,onShowResearcher,onShowOpportunity,onConnect,onApply,savedIds,toggleSaved,activities,requestRows}) {
  const recommended=peopleSeed.filter(p=>p.id!==(mode==='faculty'?'r1':'r2')).sort((a,b)=>getMockResearcherMatch(b,mode).score-getMockResearcherMatch(a,mode).score).slice(0,3);
  const projectStages=[
    {label:'Planned',shortLabel:'Plan',value:projects.filter(p=>/plan|draft/i.test(p.status||'')).length,color:RG_CHART_COLORS.slate},
    {label:'In progress',shortLabel:'Active',value:projects.filter(p=>/progress|active/i.test(p.status||'')).length,color:RG_CHART_COLORS.violet},
    {label:'Near completion',shortLabel:'Review',value:projects.filter(p=>/near|review/i.test(p.status||'')).length,color:RG_CHART_COLORS.orange},
    {label:'Completed',shortLabel:'Done',value:projects.filter(p=>/complete|done/i.test(p.status||'')).length,color:RG_CHART_COLORS.green},
    {label:'On hold',shortLabel:'Hold',value:projects.filter(p=>/hold|paused/i.test(p.status||'')).length,color:RG_CHART_COLORS.red}
  ];
  const taskStatus=[
    {label:'Backlog',value:2,color:RG_CHART_COLORS.slate},
    {label:'To do',value:5,color:RG_CHART_COLORS.violet},
    {label:'In progress',value:3,color:RG_CHART_COLORS.cyan},
    {label:'Review',value:1,color:RG_CHART_COLORS.orange},
    {label:'Done',value:4,color:RG_CHART_COLORS.green},
    {label:'Cancelled',value:1,color:RG_CHART_COLORS.red}
  ];
  return <>
    <PageHeader eyebrow="RESEARCH WORKSPACE" title={`${user.name.split(' ')[0]}, your research at a glance`} description={t('dashboardDesc')}>
      <Button variant="outline" icon="search" onClick={()=>navigate('discover')}>{t('findCollaborator')}</Button>
      <Button icon="plus" onClick={()=>navigate('opportunities')}>{t('postOpportunity')}</Button>
    </PageHeader>
    <div className="stats-grid rg-researcher-kpi-grid">
      <StatCard icon="folder" label={t('activeProjects')} value={projects.filter(p=>p.status!=='Completed').length} change="Across your workspace" tone="violet" indicator="single" indicatorColor={RG_CHART_COLORS.violet}/>
      <StatCard icon="users" label={t('collaborators')} value="8" change="3 cross-department" tone="cyan" indicator="bars" indicatorColor={RG_CHART_COLORS.violet}/>
      <StatCard icon="clock" label={t('pendingRequests')} value={requestRows.filter(r=>r.status==='Pending').length} change="Needs your attention" tone="amber" indicator="line" indicatorColor={RG_CHART_COLORS.green}/>
      <StatCard icon="sparkles" label={t('newMatches')} value="6" change="Updated in this demo" tone="green" indicator="ring" indicatorColor={RG_CHART_COLORS.slate}/>
    </div>
    <div className="rg-dashboard-chart-grid rg-researcher-chart-grid">
      <VerticalBarsPanel title="Projects by stage" subtitle="Where your current work stands" items={projectStages} footnote="Stage counts are based on the current prototype project list."/>
      <DonutAnalyticsPanel title="Task status" subtitle="A quick view of your task pipeline" data={taskStatus} centerValue={taskStatus.reduce((n,item)=>n+item.value,0)} centerLabel="tasks" footnote="Illustrative task distribution · task API not connected yet."/>
      <OngoingProjectsPanel projects={projects} navigate={navigate}/>
    </div>
    <div className="dashboard-grid">
      <section className="panel panel-recommended"><div className="panel-heading"><div><div className="eyebrow">{t('basedOn')}</div><h2>{t('recommended')}</h2></div><button className="icon-button" aria-label="See all matches" onClick={()=>navigate('matches')}><Icon name="arrow-up-right"/></button></div><div className="recommendation-list">{recommended.map(p=><ResearcherRow key={p.id} person={p} mode={mode} t={t} lang={lang} onShow={onShowResearcher} onConnect={onConnect} saved={savedIds.includes(p.id)} toggleSaved={toggleSaved}/>)}</div><button className="panel-bottom-action" onClick={()=>navigate('matches')}>See all recommended matches <Icon name="arrow-right"/></button></section>
      <section className="panel panel-opportunities"><div className="panel-heading"><div><div className="eyebrow">CURATED FOR YOUR INTERESTS</div><h2>{t('researchOpps')}</h2></div><button className="text-action" onClick={()=>navigate('opportunities')}>{t('viewAll')} <Icon name="arrow-right"/></button></div><div className="mini-opportunity-list">{opportunities.slice(0,3).map(o=><OpportunityRow key={o.id} item={o} onShow={onShowOpportunity} onApply={onApply}/>)}</div></section>
      <section className="panel panel-activity"><div className="panel-heading"><div><div className="eyebrow">YOUR NETWORK</div><h2>{t('recentActivity')}</h2></div><button className="text-action" onClick={()=>navigate('notifications')}>{t('viewAll')}</button></div><div className="activity-list">{activities.slice(0,4).map(a=><ActivityRow item={a} key={a.id}/>)}</div></section>
      <section className="panel complete-profile-panel"><div className="profile-progress-head"><span className="progress-icon"><Icon name="user"/></span><div><h2>{t('completeProfile')}</h2><p>{t('profileTip')}</p></div></div><div className="profile-progress-line"><i><AnimatedProgress value={72}/></i><b><AnimatedNumber value={72} suffix="%"/></b></div><div className="profile-missing"><Badge tone="good">3 items completed</Badge><span>Research goals · Skills · Availability</span></div><Button arrow="right" variant="outline" onClick={()=>navigate('profile')}>{t('improveProfile')}</Button></section>
    </div>
  </>;
}
function MatchBreakdown({match,t,lang='en'}) {
  if(!match)return null;
  const locale=lang==='bn'?'bn':'en';
  const translate=t||((key)=>({topicRelevance:'Topic relevance',skillComplementarity:'Skills & complementarity',availabilityFit:'Availability fit',goalAlignment:'Goal alignment',mockOnlyNote:'Illustrative mock score only · not AI-generated or a measure of research ability.'}[key]||key));
  const labels={topic:'topicRelevance',skills:'skillComplementarity',availability:'availabilityFit',goal:'goalAlignment'};
  return <div className="match-breakdown">
    <div className="match-breakdown-heading"><b>{translate('matchSignals')}</b><span>{translate('mockScoring')}</span></div><div className="match-breakdown-intro"><Icon name="sparkles" size={16}/><div><small className="match-seeker">{locale==='bn'?'নমুনা প্রোফাইল':'Demo profile'}: {match.seeker}</small><p>{match.summary?.[locale]}</p></div></div>
    <div className="match-signal-list">{match.factors.map((factor)=> <div className="match-signal" key={factor.key}>
      <div className="match-signal-head"><b>{translate(labels[factor.key]||factor.key)}</b><strong><AnimatedNumber value={factor.score} suffix="/100"/></strong></div>
      <div className="match-signal-track"><AnimatedProgress value={factor.score}/></div>
      <p>{factor.detail?.[locale]}</p>
    </div>)}</div>
    <div className="match-weight-note"><Icon name="info" size={14}/><p>{translate('matchFormula')}</p></div>
    <div className="match-caveat"><Icon name="info" size={15}/><p>{match.caveat?.[locale]}</p></div>
    <small className="match-mock-note">{translate('mockOnlyNote')}</small>
  </div>;
}
function MatchDisclosure({match,t,lang='en',compact=false,defaultOpen=false}) {
  if(!match)return null;
  return <details className={`match-disclosure ${compact?'compact':''}`} open={defaultOpen||undefined}>
    <summary><span><Icon name="sparkles" size={14}/>{(t?t('whyFit'):'Why this fit?')}</span><Icon name="chevron-down" size={14} className="match-chevron"/></summary>
    <MatchBreakdown match={match} t={t} lang={lang}/>
  </details>;
}
function ResearcherRow({person,onShow,onConnect,saved,toggleSaved,mode='student',t,lang}) {
  const match=getMockResearcherMatch(person,mode);
  return <div className="researcher-row-wrap"><div className="researcher-row"><button className="avatar-button" onClick={()=>onShow(person)}><Avatar initials={person.initials} color={person.color} size="lg" verified={person.verified}/></button><div className="researcher-row-main"><button className="name-button" onClick={()=>onShow(person)}>{person.name}</button><small>{person.title}</small><div className="tag-list">{person.interests.slice(0,2).map(x=><span key={x}>{x}</span>)}</div></div><div className="research-fit"><strong><AnimatedNumber value={match.score} suffix="%"/></strong><small>fit</small></div><button className="icon-button save-small" onClick={()=>toggleSaved(person.id)} aria-label={saved?'Unsave researcher':'Save researcher'}><Icon name="bookmark" size={16}/></button><Button icon="user-plus" size="sm" variant="outline" onClick={()=>onConnect(person)}>Connect</Button></div><MatchDisclosure match={match} t={t} lang={lang} compact/></div>;
}
function ResearcherCard({person,onShow,onConnect,saved,toggleSaved,showFit=true,mode='student',t,lang}) {
  const match=getMockResearcherMatch(person,mode);
  return <article className="researcher-card rc-researcher-card">
    <div className="rc-researcher-card-head">
      <div className="rc-researcher-avatar-line">
        <Avatar initials={person.initials} color={person.color} size="lg" verified={person.verified}/>
        <div className="rc-researcher-status-stack">
          <span className={`rc-researcher-verification ${person.verified?'is-verified':'is-unverified'}`}><i/>{person.verified?(lang==='bn'?'যাচাইকৃত':'Verified'):(lang==='bn'?'যাচাই হয়নি':'Not verified')}</span>
          <span className="rc-researcher-role">{person.role==='Faculty'?(lang==='bn'?'শিক্ষক গবেষক':'Faculty researcher'):(lang==='bn'?'শিক্ষার্থী গবেষক':'Student researcher')}</span>
        </div>
      </div>
      <button className={`icon-button bookmark-btn rc-researcher-save ${saved?'is-saved':''}`} aria-label={saved?'Remove saved':'Save'} title={saved?'Remove saved researcher':'Save researcher'} onClick={()=>toggleSaved(person.id)}><Icon name="bookmark"/></button>
    </div>

    <div className="rc-researcher-identity">
      <button className="researcher-card-name" onClick={()=>onShow(person)}>{person.name}</button>
      <p className="researcher-title">{person.title}</p>
      <div className="researcher-dept"><Icon name="building" size={13}/>{person.department}</div>
    </div>

    <p className="researcher-bio">{person.bio}</p>

    <div className="rc-researcher-focus-block">
      <div className="rc-researcher-section-label">{lang==='bn'?'গবেষণার ক্ষেত্র':'Research areas'}</div>
      <div className="topic-pills">{person.interests.slice(0,3).map(i=><span key={i}>{i}</span>)}</div>
    </div>
    <div className="rc-researcher-focus-block rc-researcher-skills-block">
      <div className="rc-researcher-section-label">{lang==='bn'?'পদ্ধতি ও দক্ষতা':'Methods & skills'}</div>
      <div className="skill-line">{person.skills.slice(0,3).map(s=><span key={s}>{s}</span>)}</div>
    </div>

    <div className="rc-researcher-meta-line">
      <span title={person.availability}><Icon name="clock" size={13}/>{person.availability}</span>
        <span title={`${person.collaborations} collaborations`}><Icon name="users" size={13}/><AnimatedNumber value={person.collaborations}/> {lang==='bn'?'সহযোগিতা':'collaborations'}</span>
    </div>

    <div className="rc-researcher-card-bottom">
      <div className="rc-researcher-fit-block">
        <div className="rc-researcher-fit-heading">
          <span>{showFit?(lang==='bn'?'গবেষণার মিল':'Research fit'):(lang==='bn'?'সহযোগিতার ইতিহাস':'Collaboration history')}</span>
          <strong>{showFit?<AnimatedNumber value={match.score} suffix="%"/>:<AnimatedNumber value={person.collaborations}/>}</strong>
        </div>
        {showFit?<div className="rc-researcher-fit-track"><AnimatedProgress value={match.score}/></div>:<small>{person.experience}</small>}
      </div>
      <Button size="sm" onClick={()=>onConnect(person)} icon="user-plus">{lang==='bn'?'যোগাযোগ':'Connect'}</Button>
    </div>

    {showFit&&<MatchDisclosure match={match} t={t} lang={lang} compact/>}
  </article>;
}
function OpportunityCard({item,onShow,onApply,appliedIds=[],savedIds=[],toggleSaved,compact=false,mode='student',t,lang}) {
  const applied=appliedIds.includes(item.id); const match=getMockOpportunityMatch(item,mode);
  return <OpportunityCardView view={fromMockOpportunity(item,match,lang)} compact={compact} lang={lang} applied={applied} saved={savedIds.includes(item.id)}
    onSave={()=>toggleSaved?toggleSaved(item.id):onShow(item)} onOpen={()=>onShow(item)} onCta={()=>onApply?onApply(item):onShow(item)} ctaLabel={applied?'Applied':'View opportunity'}/>;
}

function DiscoverPage({t,mode='student',lang='en',query,setQuery,people,researcherFilter,setResearcherFilter,roleFilter,setRoleFilter,savedSearches,setSavedSearches,notify,onShow,onConnect,savedIds,toggleSaved}) { const [sort,setSort]=useState('fit'); const visible=[...people].sort((a,b)=>sort==='fit'?getMockResearcherMatch(b,mode).score-getMockResearcherMatch(a,mode).score:sort==='name'?a.name.localeCompare(b.name):b.collaborations-a.collaborations); const saveSearch=()=>{const q=query.trim()||'';if(!q&&researcherFilter==='All departments'&&roleFilter==='All roles'){notify('Add a keyword or filter before saving this search.');return;}const label=q||`${researcherFilter} · ${roleFilter}`;if(savedSearches.some(s=>s.query===q&&s.dept===researcherFilter&&s.role===roleFilter)){notify('This search is already saved.');return;}setSavedSearches(old=>[{id:`ss-${Date.now()}`,query:q,dept:researcherFilter,role:roleFilter,alerts:true,created:'Just now'},...old]);notify(`Search saved: ${label}. Match alerts are enabled in this prototype.`);}; return <><PageHeader eyebrow="RESEARCHER DIRECTORY" title={t('discoverTitle')} description={t('discoverDesc')}><Button variant="outline" icon="sliders" onClick={()=>{setResearcherFilter('All departments');setRoleFilter('All roles');setQuery('');}}>{t('clearFilters')}</Button></PageHeader><div className="discovery-layout"><aside className="filter-panel"><div className="filter-heading"><h2><Icon name="filter" size={17}/> {t('filter')}</h2><button className="text-action" onClick={()=>{setResearcherFilter('All departments');setRoleFilter('All roles');}}>Reset</button></div><label className="field-label">Search by name or skill<div className="input-with-icon"><Icon name="search" size={16}/><input value={query} onChange={e=>setQuery(e.target.value)} placeholder="e.g. computer vision"/></div></label><label className="field-label">{t('departments')}<select value={researcherFilter} onChange={e=>setResearcherFilter(e.target.value)}>{departments.map(d=><option key={d}>{d}</option>)}</select></label><label className="field-label">{t('role')}<select value={roleFilter} onChange={e=>setRoleFilter(e.target.value)}><option>All roles</option><option>Student</option><option>Faculty</option></select></label><div className="filter-note"><Icon name="info" size={16}/><span>{t('matchFormula')}</span></div><div className="filter-preset"><span className="mini-label">POPULAR RESEARCH AREAS</span>{['Medical AI','NLP','Computer Vision','HCI','Data Engineering'].map(x=><button key={x} onClick={()=>setQuery(x)}>{x}<Icon name="arrow-up-right" size={13}/></button>)}</div><details className="saved-searches" open><summary><span><Icon name="bookmark" size={15}/> Saved searches</span><Badge>{savedSearches.length}</Badge></summary>{savedSearches.length?savedSearches.slice(0,3).map(ss=><div className="saved-search-row" key={ss.id}><button onClick={()=>{setQuery(ss.query||'');setResearcherFilter(ss.dept||'All departments');setRoleFilter(ss.role||'All roles');}}><b>{ss.query||ss.dept}</b><small>{ss.alerts?'Match alerts on':'Alerts off'} · {ss.created}</small></button><button className="icon-button small" aria-label="Delete saved search" onClick={()=>{setSavedSearches(old=>old.filter(x=>x.id!==ss.id));notify('Saved search removed.');}}><Icon name="x" size={13}/></button></div>):<p className="saved-search-empty">Save a search to return to it later.</p>}</details></aside><div className="discovery-results"><div className="results-toolbar"><div><strong>{people.length} {t('results')}</strong><span>· Research profiles</span></div><div className="results-options"><Button size="sm" variant="outline" icon="bookmark" onClick={saveSearch}>Save search</Button><label>Sort by <select value={sort} onChange={e=>setSort(e.target.value)}><option value="fit">Best fit</option><option value="recent">Most collaborative</option><option value="name">Name A–Z</option></select></label></div></div>{visible.length?<div className="researcher-grid">{visible.map(p=><ResearcherCard key={p.id} person={p} mode={mode} t={t} lang={lang} onShow={onShow} onConnect={onConnect} saved={savedIds.includes(p.id)} toggleSaved={toggleSaved}/>)}</div>:<EmptyResults title={t('noResults')} description={t('tryAgain')} action={()=>{setQuery('');setResearcherFilter('All departments');setRoleFilter('All roles');}} actionText={t('clearFilters')}/>}</div></div></>; }
function OpportunityRow({item,onShow,onApply}) { return <div className="opportunity-row"><div className={`opportunity-row-icon tone-${item.color||'sage'}`}><Icon name="book" size={17}/></div><div className="opportunity-row-copy"><button onClick={()=>onShow(item)}>{item.title}</button><small>{item.department} · {item.openings} role{item.openings===1?'':'s'} · {item.commitment}</small><div className="mini-tag-line">{item.skills.slice(0,2).map(s=><span key={s}>{s}</span>)}</div></div><button className="icon-button" aria-label="View opportunity" onClick={()=>onShow(item)}><Icon name="arrow-up-right"/></button></div>; }
function OpportunitiesPage({t,mode,lang='en',query,setQuery,items,filter,setFilter,onShow,onApply,appliedIds,onCreate,savedIds,toggleSaved}) { const [sort,setSort]=useState('relevance'); const sortedItems=[...items].sort((a,b)=>sort==='relevance'?getMockOpportunityMatch(b,mode).score-getMockOpportunityMatch(a,mode).score:sort==='deadline'?(Date.parse(a.deadline)-Date.parse(b.deadline)):0); return <><PageHeader eyebrow="RESEARCH MARKETPLACE" title={t('oppTitle')} description={t('oppDesc')}><Button onClick={onCreate} icon="plus">{t('postOpportunity')}</Button></PageHeader><div className="opportunity-intro-strip"><div className="opportunity-intro-icon"><Icon name="users" size={21}/></div><div><b>Student-led projects belong here, too.</b><p>Create an opportunity, list the skills you need, and invite collaborators across departments.</p></div><Badge tone="good">Open to all roles</Badge></div><div className="opp-toolbar"><label className="top-search opp-search page-search"><Icon name="search"/><input aria-label="Search opportunities" value={query} onChange={e=>setQuery(e.target.value)} placeholder="Search topics, skills or project titles…"/>{query&&<button type="button" className="ui-search-clear" aria-label="Clear search" onClick={()=>setQuery('')}><Icon name="x" size={14}/></button>}</label><div className="segmented-tabs">{['All','Open','Paused','Filled','Completed'].map(s=><button key={s} className={filter===s?'active':''} onClick={()=>setFilter(s)}>{s}</button>)}</div><label className="sort-label">Sort <select value={sort} onChange={e=>setSort(e.target.value)}><option value="relevance">Best fit</option><option value="deadline">Deadline soon</option><option value="newest">Recently added</option></select></label></div><div className="opportunity-results-head"><b>{items.length} opportunities</b><span>Roles across departments · Sample data</span></div>{items.length?<div className="oc-grid">{sortedItems.map(o=><OpportunityCard key={o.id} item={o} mode={mode} t={t} lang={lang} onShow={onShow} onApply={onApply} appliedIds={appliedIds} savedIds={savedIds} toggleSaved={toggleSaved}/>)}</div>:<EmptyResults title={t('noResults')} description={t('tryAgain')} action={()=>{setQuery('');setFilter('All');}} actionText={t('clearFilters')}/>}</>; }
function MatchesPage({t,mode='student',lang='en',people,opportunities,onShow,onConnect,onShowOpportunity,onApply,appliedIds,savedIds,toggleSaved,onTune}) {
  const [idea,setIdea]=useState('');
  const [builtIdea,setBuiltIdea]=useState('');
  const [teamSize,setTeamSize]=useState('3');
  const [peopleSearch,setPeopleSearch]=useState('');
  const [peopleRole,setPeopleRole]=useState('All roles');
  const [peopleSort,setPeopleSort]=useState('fit');
  const [opportunitySearch,setOpportunitySearch]=useState('');
  const [opportunitySort,setOpportunitySort]=useState('fit');
  const isBn=lang==='bn';
  const jumpTo=(id)=>document.getElementById(id)?.scrollIntoView({behavior:'smooth',block:'start'});
  const examples=isBn
    ? ['বাংলা গবেষণাপত্রের semantic search','স্বাস্থ্যসেবার জন্য explainable AI','ক্যাম্পাসে বায়ুদূষণ পর্যবেক্ষণ']
    : ['Semantic search for Bangla research papers','Explainable AI for healthcare','Campus air-quality monitoring'];
  const roles=[
    {key:'Lead',icon:'network',title:t('matchRoleLead'),description:t('matchRoleLeadDesc')},
    {key:'Domain',icon:'book',title:t('matchRoleDomain'),description:t('matchRoleDomainDesc')},
    {key:'Methods',icon:'clipboard',title:t('matchRoleMethods'),description:t('matchRoleMethodsDesc')},
    {key:'Engineering',icon:'settings',title:t('matchRoleEngineering'),description:t('matchRoleEngineeringDesc')},
    {key:'Writing',icon:'file',title:t('matchRoleWriting'),description:t('matchRoleWritingDesc')},
  ];
  const visibleRoles=roles.slice(0,Number(teamSize));
  const filteredPeople=[...people]
    .filter(person=>peopleRole==='All roles'||(peopleRole==='Students'?person.role==='Student':person.role==='Faculty'))
    .filter(person=>`${person.name} ${person.title} ${person.department} ${person.interests.join(' ')} ${person.skills.join(' ')}`.toLowerCase().includes(peopleSearch.toLowerCase().trim()))
    .sort((a,b)=>peopleSort==='fit'?getMockResearcherMatch(b,mode).score-getMockResearcherMatch(a,mode).score:peopleSort==='activity'?b.collaborations-a.collaborations:a.name.localeCompare(b.name));
  const filteredOpportunities=[...opportunities]
    .filter(item=>`${item.title} ${item.description} ${item.department} ${item.topic} ${item.skills.join(' ')}`.toLowerCase().includes(opportunitySearch.toLowerCase().trim()))
    .sort((a,b)=>opportunitySort==='fit'?getMockOpportunityMatch(b,mode).score-getMockOpportunityMatch(a,mode).score:opportunitySort==='deadline'?Date.parse(a.deadline)-Date.parse(b.deadline):a.title.localeCompare(b.title));
  const build=()=>{if(!idea.trim())return;setBuiltIdea(idea.trim());};
  const signals=[
    {key:'topic',icon:'book',weight:35,title:t('matchMethodTopic'),description:t('matchMethodTopicDesc')},
    {key:'skills',icon:'network',weight:30,title:t('matchMethodSkills'),description:t('matchMethodSkillsDesc')},
    {key:'availability',icon:'calendar',weight:20,title:t('matchMethodAvailability'),description:t('matchMethodAvailabilityDesc')},
    {key:'goals',icon:'check-circle',weight:15,title:t('matchMethodGoals'),description:t('matchMethodGoalsDesc')},
  ];
  return <div className="matches-page">
    <div className="matches-page-heading">
      <div className="matches-page-title">
        <div className="eyebrow"><span className="matches-live-dot"/>{t('matchPageEyebrow')}</div>
        <h1>{t('matchesTitle')}</h1>
        <p>{t('matchesDesc')}</p>
      </div>
      <Button icon="sliders" variant="outline" onClick={onTune}>{isBn?'পছন্দ ও প্রোফাইল ঠিক করুন':'Tune my preferences'}</Button>
    </div>

    <div className="matches-overview-grid">
      <article className="matches-overview-card people-overview"><span className="overview-icon"><Icon name="users" size={18}/></span><div><strong><AnimatedNumber value={people.length}/></strong><b>{t('matchSummaryPeople')}</b><small>{t('matchSummaryNote')}</small></div><button onClick={()=>jumpTo('match-people')} aria-label={t('matchJumpPeople')}><Icon name="arrow-up-right" size={16}/></button></article>
      <article className="matches-overview-card opportunity-overview"><span className="overview-icon"><Icon name="folder" size={18}/></span><div><strong><AnimatedNumber value={opportunities.length}/></strong><b>{t('matchSummaryOpps')}</b><small>{t('matchSummaryNote')}</small></div><button onClick={()=>jumpTo('match-opportunities')} aria-label={t('matchJumpOpps')}><Icon name="arrow-up-right" size={16}/></button></article>
      <article className="matches-overview-card signals-overview"><span className="overview-icon"><Icon name="trending" size={18}/></span><div><strong><AnimatedNumber value={4} decimals={0}/></strong><b>{t('matchSummarySignals')}</b><small>{isBn?'প্রতিটি স্কোরের ব্যাখ্যা আছে':'Every score has an explanation'}</small></div><button onClick={()=>jumpTo('match-methodology')} aria-label={t('matchJumpMethod')}><Icon name="arrow-up-right" size={16}/></button></article>
    </div>

    <nav className="matches-anchor-nav" aria-label={isBn?'ম্যাচ পেজের বিভাগ':'Match page sections'}>
      <span>{isBn?'দ্রুত যান':'Jump to'}</span>
      <button onClick={()=>jumpTo('match-planner')}><Icon name="sparkles" size={14}/>{isBn?'আইডিয়া থেকে টিম':'Idea to team'}</button>
      <button onClick={()=>jumpTo('match-methodology')}><Icon name="trending" size={14}/>{t('matchJumpMethod')}</button>
      <button onClick={()=>jumpTo('match-people')}><Icon name="users" size={14}/>{t('matchJumpPeople')} <small>{people.length}</small></button>
      <button onClick={()=>jumpTo('match-opportunities')}><Icon name="folder" size={14}/>{t('matchJumpOpps')} <small>{opportunities.length}</small></button>
    </nav>

    <section className="match-planner-card" id="match-planner">
      <div className="match-section-kicker"><span className="match-step-number">01</span><Badge tone="lilac"><Icon name="sparkles" size={12}/>{t('matchPlannerEyebrow')}</Badge></div>
      <div className="match-planner-layout">
        <div className="match-planner-formside">
          <div className="match-planner-heading"><h2>{t('matchPlannerTitle')}</h2><p>{t('matchPlannerDesc')}</p></div>
          <form className="match-planner-form" onSubmit={e=>{e.preventDefault();build();}}>
            <label htmlFor="idea-text">{t('matchPlannerPrompt')}</label>
            <textarea id="idea-text" rows="3" value={idea} onChange={e=>setIdea(e.target.value)} placeholder={t('matchPlannerPlaceholder')}/>
            <div className="match-example-row"><span>{t('matchTryPrompt')}</span>{examples.map((example,i)=><button type="button" key={i} onClick={()=>{setIdea(example);setBuiltIdea('');}}>{example}</button>)}</div>
            <div className="match-planner-form-footer">
              <label className="match-team-size"><span><Icon name="users" size={15}/>{t('matchTeamSize')}</span><select value={teamSize} onChange={e=>setTeamSize(e.target.value)}><option value="2">2 {isBn?'জন':'people'}</option><option value="3">3 {isBn?'জন':'people'}</option><option value="4">4 {isBn?'জন':'people'}</option><option value="5">5 {isBn?'জন':'people'}</option></select></label>
              <Button type="submit" disabled={!idea.trim()} icon="sparkles">{t('matchSuggestTeam')}</Button>
            </div>
          </form>
        </div>
        <aside className="match-planner-guide">
          <div className="match-guide-top"><span className="match-guide-icon"><Icon name="network" size={21}/></span><div><b>{t('matchPlannerStepsTitle')}</b><small>{isBn?'তিনটি সহজ ধাপ':'Three simple steps'}</small></div></div>
          <div className="match-guide-step"><span>01</span><div><b>{t('matchPlannerStepOne')}</b><small>{t('matchPlannerStepOneDesc')}</small></div></div>
          <div className="match-guide-step"><span>02</span><div><b>{t('matchPlannerStepTwo')}</b><small>{t('matchPlannerStepTwoDesc')}</small></div></div>
          <div className="match-guide-step"><span>03</span><div><b>{t('matchPlannerStepThree')}</b><small>{t('matchPlannerStepThreeDesc')}</small></div></div>
          <div className="match-guide-privacy"><Icon name="shield" size={14}/>{t('matchPlannerPrivacy')}</div>
        </aside>
      </div>
      {builtIdea&&<div className="match-team-result">
        <div className="match-team-result-head"><div className="match-result-check"><Icon name="check" size={17}/></div><div><span className="mini-label">{t('matchTeamPlanSubtitle')}</span><h3>{t('matchTeamPlanTitle')}</h3><p>“{builtIdea}”</p></div><Badge tone="good">{teamSize} {isBn?'জন':'people'}</Badge><button className="icon-button" onClick={()=>setBuiltIdea('')} aria-label={t('close')}><Icon name="x"/></button></div>
        <div className="match-team-role-grid">{visibleRoles.map((role,i)=><article className="match-team-role" key={role.key}><div className="match-team-role-top"><span>{String(i+1).padStart(2,'0')}</span><Icon name={role.icon} size={17}/></div><b>{role.title}</b><p>{role.description}</p></article>)}</div>
        <div className="match-team-result-note"><Icon name="info" size={15}/>{t('matchTeamPlanNote')}</div>
      </div>}
    </section>

    <section className="match-methodology-card" id="match-methodology">
      <div className="match-methodology-heading"><div><div className="eyebrow">{t('matchMethodEyebrow')}</div><h2>{t('matchMethodTitle')}</h2><p>{t('matchMethodDesc')}</p></div><Badge tone="good"><Icon name="check-circle" size={12}/>{isBn?'ব্যাখ্যাযোগ্য':'Explainable'}</Badge></div>
      <div className="match-signal-tiles">{signals.map((signal,i)=><article className={`match-signal-tile signal-${signal.key}`} key={signal.key}><div className="match-signal-tile-top"><span className="match-signal-tile-icon"><Icon name={signal.icon} size={17}/></span><b>{String(i+1).padStart(2,'0')}</b></div><strong><AnimatedNumber value={signal.weight} suffix="%"/></strong><h3>{signal.title}</h3><p>{signal.description}</p><div className="match-weight-track"><AnimatedProgress value={signal.weight/35*100}/></div></article>)}</div>
      <details className="match-weight-details"><summary><span><Icon name="info" size={15}/>{t('matchMethodFormulaTitle')}</span><Icon name="chevron-down" size={15}/></summary><p>{t('matchMethodFormulaDesc')}</p><div className="match-formula-bar">{signals.map(s=><span key={s.key}>{s.title} <b>{s.weight}%</b></span>)}</div></details>
      <div className="match-methodology-note"><Icon name="info" size={16}/><p>{t('matchMethodDisclaimer')}</p></div>
    </section>

    <section className="match-results-section" id="match-people">
      <div className="match-results-heading"><div><div className="eyebrow">02 · {isBn?'ব্যক্তি':'PEOPLE'}</div><h2>{t('matchPeopleTitle')}</h2><p>{t('matchPeopleDesc')}</p></div><Badge>{filteredPeople.length} {t('matchResultPeople')}</Badge></div>
      <div className="match-results-toolbar rc-match-discovery-toolbar">
        <label className="match-results-search rc-match-search-field">
          <span className="rc-match-search-icon"><Icon name="search" size={17}/></span>
          <input aria-label={t('matchSearchPeople')} value={peopleSearch} onChange={e=>setPeopleSearch(e.target.value)} placeholder={t('matchSearchPeople')}/>
          {peopleSearch&&<button type="button" onClick={()=>setPeopleSearch('')} aria-label={t('matchClearSearch')}><Icon name="x" size={14}/></button>}
          <span className="rc-match-search-hint">{peopleSearch?`${filteredPeople.length} ${isBn?'টি ফলাফল':'found'}`:(isBn?'গবেষক · দক্ষতা · বিষয়':'People · skills · topics')}</span>
        </label>
        <div className="rc-match-toolbar-roles">
          <span className="rc-match-toolbar-caption">{t('role')}</span>
          <div className="match-role-filters">
            <button className={peopleRole==='All roles'?'active':''} onClick={()=>setPeopleRole('All roles')}>{t('matchAllRoles')}</button>
            <button className={peopleRole==='Students'?'active':''} onClick={()=>setPeopleRole('Students')}>{t('matchRoleStudents')}</button>
            <button className={peopleRole==='Faculty'?'active':''} onClick={()=>setPeopleRole('Faculty')}>{t('matchRoleFaculty')}</button>
          </div>
        </div>
        <label className="match-sort-label rc-match-sort-control"><span>{t('matchSortBy')}</span><span className="rc-match-sort-select"><Icon name="sliders" size={14}/><select value={peopleSort} onChange={e=>setPeopleSort(e.target.value)}><option value="fit">{t('matchSortFit')}</option><option value="activity">{t('matchSortActivity')}</option><option value="name">{t('matchSortName')}</option></select><Icon name="chevron-down" size={13}/></span></label>
      </div>
      {filteredPeople.length?<div className="researcher-grid match-grid">{filteredPeople.map(person=><ResearcherCard key={person.id} person={person} mode={mode} t={t} lang={lang} onShow={onShow} onConnect={onConnect} saved={savedIds.includes(person.id)} toggleSaved={toggleSaved}/>)}</div>:<EmptyResults title={t('matchNoPeople')} description={t('matchNoPeopleDesc')} action={()=>{setPeopleSearch('');setPeopleRole('All roles');}} actionText={t('matchClearFilters')}/>}
    </section>

    <section className="match-results-section match-opportunities-section" id="match-opportunities">
      <div className="match-results-heading"><div><div className="eyebrow">03 · {isBn?'গবেষণার সুযোগ':'OPPORTUNITIES'}</div><h2>{t('matchOppsTitle')}</h2><p>{t('matchOppsDesc')}</p></div><Badge>{filteredOpportunities.length} {t('matchResultOpps')}</Badge></div>
      <div className="match-results-toolbar rc-match-discovery-toolbar rc-match-opportunity-toolbar">
        <label className="match-results-search rc-match-search-field">
          <span className="rc-match-search-icon"><Icon name="search" size={17}/></span>
          <input aria-label={t('matchSearchOpps')} value={opportunitySearch} onChange={e=>setOpportunitySearch(e.target.value)} placeholder={t('matchSearchOpps')}/>
          {opportunitySearch&&<button type="button" onClick={()=>setOpportunitySearch('')} aria-label={t('matchClearSearch')}><Icon name="x" size={14}/></button>}
          <span className="rc-match-search-hint">{filteredOpportunities.length} {isBn?'টি সুযোগ':'opportunities'}</span>
        </label>
        <label className="match-sort-label rc-match-sort-control"><span>{t('matchSortBy')}</span><span className="rc-match-sort-select"><Icon name="sliders" size={14}/><select value={opportunitySort} onChange={e=>setOpportunitySort(e.target.value)}><option value="fit">{t('matchOppsSortFit')}</option><option value="deadline">{t('matchOppsSortDeadline')}</option><option value="name">{t('matchOppsSortName')}</option></select><Icon name="chevron-down" size={13}/></span></label>
      </div>
      {filteredOpportunities.length?<div className="opportunity-grid">{filteredOpportunities.map(item=><OpportunityCard key={item.id} item={item} mode={mode} t={t} lang={lang} onShow={onShowOpportunity} onApply={onApply} appliedIds={appliedIds} savedIds={savedIds} toggleSaved={toggleSaved}/>)}</div>:<EmptyResults title={t('matchNoOpps')} description={t('matchNoOppsDesc')} action={()=>setOpportunitySearch('')} actionText={t('matchClearSearch')}/>}
    </section>
  </div>;
}
function ProjectsPage({t,projects,onCreate,notify}) { const [tab,setTab]=useState('All projects'),[selected,setSelected]=useState(null); const rows=projects.filter(p=>tab==='All projects'||(tab==='In progress'&&p.status.toLowerCase().includes('progress'))||(tab==='Planning'&&p.status.toLowerCase().includes('planning'))||(tab==='Completed'&&p.status.toLowerCase().includes('completed'))); return <><PageHeader title={t('projectsTitle')} description={t('projectsDesc')}><Button onClick={onCreate} icon="plus">{t('createProject')}</Button></PageHeader><div className="segmented-tabs project-tabs">{['All projects','In progress','Planning','Completed'].map(x=><button key={x} className={tab===x?'active':''} onClick={()=>setTab(x)}>{x}</button>)}</div><div className="projects-grid">{rows.map(p=><article className="project-card" key={p.id}><div className="project-top"><div className={`project-icon tone-${p.color||'sage'}`}><Icon name="folder" size={21}/></div><Badge tone={p.status==='Completed'?'good':p.progress>80?'blue':'neutral'} dot>{p.status}</Badge><button className="icon-button" onClick={()=>notify('Project actions are mock-only in this prototype.')}><Icon name="more"/></button></div><div className="project-topic">{p.topic}</div><h3>{p.title}</h3><p>Led by <b>{p.lead}</b></p><div className="project-progress-meta"><span>{t('progress')}</span><b>{p.progress}%</b></div><div className="progress-bar"><span style={{width:`${p.progress}%`}}/></div><div className="project-data"><span><Icon name="users" size={14}/>{p.members} members</span><span><Icon name="file" size={14}/>{p.deliverables} deliverables</span></div><div className="project-next"><div><small>NEXT MILESTONE</small><b>{p.next}</b></div><Badge>{p.date}</Badge></div><button className="project-open-button" onClick={()=>setSelected(p)}>Open workspace <Icon name="arrow-up-right" size={15}/></button></article>)}</div>{!rows.length&&<EmptyResults title="No projects in this view" description="Try another project status or create a new project." action={onCreate} actionText={t('createProject')}/ >}{selected&&<ProjectWorkspace project={selected} close={()=>setSelected(null)} notify={notify}/>}</>; }
function WorkspaceTracker({ project, tasks }) {
  const statusMeta = [
    { id: 'backlog', label: 'Backlog', color: RG_CHART_COLORS.slate },
    { id: 'todo', label: 'To Do', color: RG_CHART_COLORS.violet },
    { id: 'in-progress', label: 'In Progress', color: RG_CHART_COLORS.cyan },
    { id: 'review', label: 'Review', color: RG_CHART_COLORS.orange },
    { id: 'done', label: 'Done', color: RG_CHART_COLORS.green },
    { id: 'cancelled', label: 'Cancelled', color: RG_CHART_COLORS.red }
  ];
  const statusData = statusMeta.map(status => ({
    ...status,
    value: tasks.filter(task => task.status === status.id).length
  }));
  const done = statusData.find(status => status.id === 'done')?.value || 0;
  const taskTotal = tasks.length;
  const completion = taskTotal ? Math.round(done / taskTotal * 100) : 0;
  const projectProgress = Math.max(0, Math.min(100, Number(project.progress) || 0));
  const phases = ['Plan', 'Research', 'Build', 'Review', 'Complete'];
  const activePhase = Math.min(4, Math.floor(projectProgress / 20));

  return <div className="rg-workspace-tracker-grid">
    <section className="rg-workspace-tracker-card rg-project-pulse-card">
      <div className="rg-workspace-tracker-head">
        <div><span className="eyebrow">PROJECT TRACKER</span><h3>Project progress</h3></div>
        <Badge tone={projectProgress >= 90 ? 'good' : 'neutral'} dot>{project.status}</Badge>
      </div>
      <div className="rg-project-pulse-body">
        <div className="rg-project-vertical-track" aria-label={`Project ${projectProgress}% complete`}>
          <span style={{ height: `${projectProgress}%` }} />
        </div>
        <div className="rg-project-pulse-copy">
          <strong>{projectProgress}<small>%</small></strong>
          <span>Overall progress</span>
          <div className="rg-project-pulse-meta">
            <div><b>{project.members}</b><small>Members</small></div>
            <div><b>{project.deliverables}</b><small>Deliverables</small></div>
          </div>
        </div>
      </div>
      <div className="rg-project-phase-track" aria-label={`Current phase: ${phases[activePhase]}`}>
        <div className="rg-project-phase-line"><span style={{ width: `${projectProgress}%` }} /></div>
        {phases.map((phase, index) => <div className={`rg-project-phase ${index < activePhase ? 'is-complete' : ''} ${index === activePhase ? 'is-current' : ''}`} key={phase}>
          <i>{index < activePhase ? <Icon name="check" size={10}/> : index + 1}</i>
          <span>{phase}</span>
        </div>)}
      </div>
    </section>

    <section className="rg-workspace-tracker-card rg-task-distribution-card">
      <div className="rg-workspace-tracker-head">
        <div><span className="eyebrow">TASK HEALTH</span><h3>Task distribution</h3></div>
        <Badge>{taskTotal} tasks</Badge>
      </div>
      <div className="rg-task-distribution-body">
        <DonutChart data={statusData} centerValue={taskTotal} centerLabel="TASKS" size={174}/>
        <ChartLegend items={statusData}/>
      </div>
      <div className="rg-task-completion-line">
        <div><span>Task completion</span><b>{completion}%</b></div>
        <div className="rg-task-completion-track"><span style={{ width: `${completion}%` }}/></div>
      </div>
    </section>
  </div>;
}

function ProjectWorkspace({project,close,notify}) {
  const [tasks,setTasks]=useState([
    {id:'t1',title:'Agree on research question and scope',owner:'All members',status:'done'},
    {id:'t2',title:'Complete literature mapping',owner:'Arif Hasan',status:'done'},
    {id:'t3',title:project.next||'Review the next milestone',owner:'Project team',status:'in-progress'},
    {id:'t4',title:'Record contribution evidence',owner:'Each collaborator',status:'todo'}
  ]);
  const [claim,setClaim]=useState('');
  const [contributions,setContributions]=useState([
    {name:'Arif Hasan',role:'Retrieval baseline',status:'Confirmed by 2 collaborators',date:'Nov 12'},
    {name:'Samia Karim',role:'Literature and domain notes',status:'Awaiting confirmation',date:'Nov 14'}
  ]);
  const [tab,setTab]=useState('Overview');
  const done=tasks.filter(task=>task.status==='done').length;
  const statusOptions=[
    ['backlog','Backlog'],['todo','To Do'],['in-progress','In Progress'],
    ['review','Review'],['done','Done'],['cancelled','Cancelled']
  ];
  const updateTask=(taskId,status)=>setTasks(old=>old.map(task=>task.id===taskId?{...task,status}:task));

  return <div className="modal-backdrop rg-workspace-backdrop" role="presentation" onMouseDown={e=>{if(e.target===e.currentTarget)close();}}>
    <section className="workspace-modal rg-workspace-modal" role="dialog" aria-modal="true" aria-labelledby="workspace-title">
      <header className="workspace-modal-head rg-workspace-modal-head">
        <div className="rg-workspace-title-block">
          <div className="eyebrow"><Icon name="folder" size={13}/> PROJECT WORKSPACE · {project.topic}</div>
          <h2 id="workspace-title">{project.title}</h2>
          <div className="rg-workspace-meta-row">
            <span><Icon name="user" size={13}/>{project.lead}</span>
            <span><Icon name="users" size={13}/>{project.members} collaborators</span>
            <Badge tone="good"><Icon name="lock" size={11}/> Private workspace</Badge>
          </div>
        </div>
        <button className="icon-button rg-workspace-close" aria-label="Close workspace" onClick={close}><Icon name="x"/></button>
      </header>

      <div className="workspace-tabs rg-workspace-tabs">
        {[
          ['Overview','home'],['Tasks & milestones','check-square'],
          ['Contributions','file'],['Agreements','clipboard']
        ].map(([label,icon])=><button key={label} className={tab===label?'active':''} onClick={()=>setTab(label)}><Icon name={icon} size={15}/>{label}</button>)}
      </div>

      <div className="workspace-modal-body rg-workspace-modal-body">
        {tab==='Overview'&&<>
          <div className="workspace-overview-stats rg-workspace-overview-stats">
            <div><span>Project progress</span><b>{project.progress}%</b><small><i className="rg-kpi-dot rg-kpi-violet"/> Current progress</small></div>
            <div><span>Team members</span><b>{project.members}</b><small><i className="rg-kpi-dot rg-kpi-cyan"/> Active collaborators</small></div>
            <div><span>Deliverables</span><b>{project.deliverables}</b><small><i className="rg-kpi-dot rg-kpi-green"/> Project outputs</small></div>
          </div>
          <WorkspaceTracker project={project} tasks={tasks}/>
          <div className="workspace-section rg-workspace-section">
            <div className="rg-workspace-section-head"><h3>Next milestone</h3><Badge tone="warning" dot>In progress</Badge></div>
            <div className="next-milestone rg-next-milestone"><span><Icon name="calendar"/></span><div><b>{project.next}</b><small>Target date · {project.date}</small></div></div>
          </div>
          <div className="rg-workspace-overview-lower">
            <div className="workspace-section rg-workspace-section">
              <h3>Working agreement</h3>
              <p>Align on responsibilities, timeline, data access and research credit before work begins.</p>
              <Button variant="outline" icon="edit" onClick={()=>notify('Agreement editor is a local mock action.')}>Review agreement</Button>
            </div>
            <div className="workspace-section rg-workspace-section">
              <h3>Recent contributions</h3>
              {contributions.slice(0,2).map((c,i)=><div className="contribution-row" key={i}><span className="contribution-check"><Icon name="check"/></span><div><b>{c.role}</b><small>{c.name} · {c.status}</small></div></div>)}
            </div>
          </div>
        </>}

        {tab==='Tasks & milestones'&&<>
          <div className="workspace-progress-head rg-workspace-task-head">
            <div><span className="eyebrow">TASK MANAGEMENT</span><h3>Project tasks</h3><p>Move each item through its workflow stage.</p></div>
            <div className="rg-task-count-pill"><strong>{done}/{tasks.length}</strong><span>completed</span></div>
          </div>
          <WorkspaceTracker project={project} tasks={tasks}/>
          <div className="task-list rg-workspace-task-list">
            {tasks.map(task=><div className={`task-row rg-workspace-task-row ${task.status==='done'?'task-done':''}`} key={task.id}>
              <span className={`rg-task-status-mark rg-task-status-${task.status}`}><Icon name={task.status==='done'?'check':task.status==='review'?'eye':task.status==='cancelled'?'x':task.status==='backlog'?'folder':task.status==='in-progress'?'clock':'info'} size={15}/></span>
              <span className="rg-task-row-copy"><b>{task.title}</b><small>Assigned to {task.owner}</small></span>
              <label className="rg-task-status-control"><span className="sr-only">Task status</span><select value={task.status} onChange={e=>updateTask(task.id,e.target.value)} aria-label={`Status for ${task.title}`}>
                {statusOptions.map(([value,label])=><option value={value} key={value}>{label}</option>)}
              </select></label>
            </div>)}
          </div>
          <div className="workspace-note rg-workspace-note"><Icon name="info"/><span>Task changes in this workspace are local prototype state; production records should retain the actor and timestamp for every change.</span></div>
        </>}

        {tab==='Contributions'&&<>
          <div className="workspace-progress-head">
            <div><h3>Contribution ledger</h3><p>Record work with evidence. Collaborators can confirm or dispute entries.</p></div>
            <Badge tone="good">Evidence-led</Badge>
          </div>
          <form className="contribution-add" onSubmit={e=>{e.preventDefault();if(!claim.trim())return;setContributions(old=>[{name:'Arif Hasan',role:claim.trim(),status:'Awaiting confirmation',date:'Just now'},...old]);setClaim('');notify('Contribution claim recorded locally.');}}>
            <input value={claim} onChange={e=>setClaim(e.target.value)} placeholder="Describe your contribution…"/>
            <Button type="submit" icon="plus">Add record</Button>
          </form>
          <div className="contribution-ledger">{contributions.map((c,i)=><div className="ledger-row" key={i}><span className="ledger-avatar"><Icon name="file"/></span><div><b>{c.role}</b><small>{c.name} · {c.date}</small><span className="ledger-status">{c.status}</span></div><button className="icon-button" aria-label="Contribution details" onClick={()=>notify('Evidence details are mock only.')}><Icon name="arrow-up-right"/></button></div>)}</div>
        </>}

        {tab==='Agreements'&&<>
          <div className="agreement-intro rg-agreement-intro"><span><Icon name="clipboard" size={22}/></span><div><h3>Project expectations</h3><p>Make the collaboration fair and predictable before the project gets busy.</p></div></div>
          {[['Responsibilities','Each member has an agreed work area and clear deliverables.'],['Authorship and credit','Discuss contribution-based credit early; final decisions follow the applicable research policy.'],['Data and confidentiality','Use project-level access controls and do not share restricted data outside the team.'],['Communication','Agree a reasonable meeting cadence, response expectations and how blockers are raised.']].map(([a,b],i)=><div className="agreement-item" key={a}><span>{String(i+1).padStart(2,'0')}</span><div><b>{a}</b><small>{b}</small></div><Badge>{i===0?'Draft':'Discuss'}</Badge></div>)}
          <Button variant="outline" icon="edit" onClick={()=>notify('Agreement update request saved locally.')}>Request agreement update</Button>
        </>}
      </div>

      <footer className="workspace-modal-foot rg-workspace-modal-foot">
        <span><Icon name="shield" size={14}/> Project membership controls access. Keep sensitive research material private.</span>
        <Button icon="check" onClick={close}>Done</Button>
      </footer>
    </section>
  </div>;
}
function RequestsPage({t,rows,onStatus,notify}) { const [filter,setFilter]=useState('All requests'); return <><PageHeader title={t('requestsTitle')} description={t('requestsDesc')}/><div className="segmented-tabs request-tabs">{['All requests','Incoming','Sent by you','Pending','Accepted'].map(x=><button key={x} className={filter===x?'active':''} onClick={()=>setFilter(x)}>{x}</button>)}</div><div className="request-list panel">{rows.filter(r=>filter==='All requests'||filter==='Incoming'&&r.direction==='incoming'||filter==='Sent by you'&&r.direction==='outgoing'||filter===r.status).map(r=><div className="request-card" key={r.id}><Avatar initials={r.initials} color={r.color} size="lg"/><div className="request-card-copy"><div className="request-card-top"><b>{r.title}</b><Badge tone={r.status==='Accepted'?'good':r.status==='Declined'?'warning':'neutral'} dot>{r.status}</Badge></div><div className="request-person">{r.name} · {r.detail} · {r.direction==='incoming'?'Incoming request':'Sent by you'}</div><p>{r.message}</p>{r.status==='Pending'&&<div className="request-actions">{r.direction==='incoming'?<><Button size="sm" onClick={()=>onStatus(r.id,'Accepted')} icon="check">{t('accept')}</Button><Button icon="x" size="sm" variant="outline" onClick={()=>onStatus(r.id,'Declined')}>{t('decline')}</Button></>:<Button icon="x" size="sm" variant="outline" onClick={()=>onStatus(r.id,'Withdraw')}>{t('withdraw')}</Button>}<button className="text-action" onClick={()=>notify('Request details shown in this local prototype.')}>View context</button></div>}</div></div>)}</div></>; }
function MessagesPage({t,messages,setMessages,active,setActive,draft,setDraft,notify}) { const thread=messages.find(m=>m.id===active)||messages[0]; const send=()=>{if(!draft.trim())return;setMessages(old=>old.map(m=>m.id===thread.id?{...m,last:draft,time:'Now',unread:false,messages:[...m.messages,{from:'me',text:draft,time:'Just now'}]}:m));setDraft('');notify('Message added to local mock conversation.');}; return <><PageHeader title={t('messagesTitle')} description={t('messagesDesc')}/><div className="messages-layout panel"><aside className="conversation-list"><div className="conversation-heading"><b>Conversations</b><Badge>{messages.length}</Badge><button className="icon-button" onClick={()=>notify('Start conversation via a verified collaboration request.')}><Icon name="plus"/></button></div>{messages.map(m=><button className={`conversation-item ${m.id===active?'active':''}`} key={m.id} onClick={()=>setActive(m.id)}><Avatar initials={m.initials} color={m.color}/><span><b>{m.name}</b><small>{m.last}</small></span>{m.unread&&<i className="unread-dot"/>}</button>)}</aside><section className="conversation-thread"><header className="thread-header"><Avatar initials={thread.initials} color={thread.color}/><div><b>{thread.name}</b><small>{thread.role} · Verified university member</small></div><button className="icon-button" onClick={()=>notify('Conversation menu: report, mute and archive (demo).')}><Icon name="more"/></button></header><div className="thread-context"><Icon name="folder" size={15}/><span><b>Project conversation</b><small>Research collaboration · Keep project decisions documented.</small></span><Badge tone="good">Private</Badge></div><div className="thread-messages">{thread.messages.map((m,i)=><div key={i} className={`chat-line ${m.from==='me'?'mine':''}`}><div className="chat-bubble">{m.text}<small>{m.time}</small></div></div>)}</div><div className="thread-composer"><textarea value={draft} onChange={e=>setDraft(e.target.value)} placeholder={t('messagePlaceholder')} rows="2" onKeyDown={e=>{if(e.key==='Enter'&&!e.shiftKey){e.preventDefault();send();}}}/><div><span><Icon name="shield" size={14}/> Don't share confidential research data without project permission.</span><Button onClick={send} disabled={!draft.trim()} icon="send">{t('send')}</Button></div></div></section></div></>; }

function FeedbackPage({t,rows,onStart}) { return <><PageHeader title={t('feedbackTitle')} description={t('feedbackDesc')}/><div className="feedback-principle"><div className="principle-icon"><Icon name="shield" size={21}/></div><div><b>Reputation through verified collaboration</b><p>Feedback is available only after a confirmed project relationship. Detailed comments remain private by default, and every participant can report or appeal a review.</p></div><Badge tone="good">Fairness first</Badge></div><div className="feedback-summary-grid"><StatCard icon="check-circle" label="Verified collaborations" value="8" change="Across 3 projects" tone="sage"/><StatCard icon="star" label="Feedback completed" value="6" change="2 awaiting your response" tone="amber"/><StatCard icon="shield" label="Feedback policy" value="Protected" change="Report & appeal available" tone="blue"/></div><SectionTitle title="Feedback to complete" caption="Share specific, constructive feedback about a completed collaboration."/><div className="feedback-list">{rows.map(r=><article className="feedback-card" key={r.id}><Avatar initials={r.initials} color={r.color} size="lg"/><div className="feedback-card-main"><div className="feedback-title-row"><b>{r.person}</b><Badge tone={r.status==='Submitted'?'good':r.status==='Ready'?'blue':'neutral'}>{r.status}</Badge></div><p>{r.role} · <strong>{r.project}</strong></p><div className="criteria-tags">{r.criteria.map(c=><span key={c}>{c}</span>)}</div><div className="feedback-due"><Icon name="calendar" size={14}/> Due {r.due}</div></div>{r.status!=='Submitted'?<Button onClick={()=>onStart(r)} icon="edit">{t('leaveFeedback')}</Button>:<Button arrow="right" variant="outline" onClick={()=>onStart(r)}>View summary</Button>}</article>)}</div><div className="feedback-note"><Icon name="info" size={17}/><div><b>Feedback is not a formal academic evaluation.</b><p>Do not use platform reviews alone for grades, hiring, scholarships or academic discipline. Ratings must not be used to coerce another person into a favorable review.</p></div></div></>; }
function PortfolioPage({t,user,projects,notify,onEdit,onSettings,affiliationVerified=false}) { return <><PageHeader title={t('portfolioTitle')} description={t('portfolioDesc')}><Button variant="outline" onClick={()=>notify('CV parsing is planned, but no file is uploaded or processed in this prototype.')} icon="upload">Import CV</Button><Button variant="outline" onClick={()=>notify('Portfolio preview exported as a mock action.')} icon="download">Export portfolio</Button><Button onClick={onEdit} icon="edit">Edit profile</Button></PageHeader><div className="portfolio-cover"><div className="cover-pattern"><span/><span/><span/><span/></div><div className="portfolio-user"><Avatar initials={user.initials} color={user.color} size="2xl" verified={affiliationVerified}/><div><div className="portfolio-name-row"><h2>{user.name}</h2><Badge tone={affiliationVerified?'good':'warning'}>{affiliationVerified?<><Icon name="check-circle" size={12}/> University affiliation verified</>:'Affiliation not verified'}</Badge></div><p>{user.role} · {user.dept} · Daffodil International University</p><div className="portfolio-links"><span><Icon name="mail" size={14}/> Profile contact is protected</span><span><Icon name="globe" size={14}/> {user.dept} community</span></div></div><button className="icon-button portfolio-visibility" onClick={onSettings} aria-label="Profile visibility settings"><Icon name="eye"/></button></div></div><div className="portfolio-stat-grid"><StatCard icon="folder" label="Completed projects" value="2" change="1 contribution confirmed" tone="sage"/><StatCard icon="users" label="Collaborations" value="8" change="3 departments" tone="blue"/><StatCard icon="check-square" label="Skills with evidence" value="5" change="Portfolio-linked" tone="lilac"/><StatCard icon="graduation" label="Mentoring / learning" value="3" change="Across research themes" tone="amber"/></div><div className="portfolio-grid"><section className="panel"><SectionTitle title="Research interests"/><div className="topic-pills large-pills">{['Retrieval-Augmented Generation','Natural Language Processing','Research Tooling','Reliable AI'].map(s=><span key={s}>{s}</span>)}</div><SectionTitle title="Skills & evidence" caption="Self-reported and project-confirmed skills are labelled separately."/><div className="evidence-list">{[['Python','Confirmed in Bangla Research Paper Search'],['FastAPI','Project deliverable linked'],['Vector Search','Self-reported'],['Evaluation Design','Collaborator-confirmed']].map(([s,e],i)=><div className="evidence-row" key={s}><div className="evidence-skill"><span className="evidence-check"><Icon name="check" size={14}/></span><b>{s}</b></div><span>{e}</span><Badge tone={i===2?'neutral':'good'}>{i===2?'Self-reported':'Evidence linked'}</Badge></div>)}</div></section><section className="panel"><SectionTitle title="Research contributions" caption="Participation and contribution evidence from completed work."/><div className="portfolio-projects">{projects.map(p=><div className="portfolio-project" key={p.id}><div className={`project-icon tone-${p.color||'sage'}`}><Icon name="folder"/></div><div><b>{p.title}</b><small>{p.topic} · {p.members} collaborators</small><Badge tone={p.progress===100?'good':'neutral'}>{p.progress===100?'Completed':'In progress'}</Badge></div><button className="icon-button" onClick={()=>notify('Mock contribution evidence details.')}><Icon name="arrow-up-right"/></button></div>)}</div><div className="portfolio-disclaimer"><Icon name="shield" size={15}/><span>Only confirmed contribution records appear as verified. Publication or authorship claims require their own evidence.</span></div></section></div></>; }
function SavedPage({t,lang='en',mode='student',people,opportunities,onShow,onShowOpportunity,toggleSaved,onNavigate}) { return <><PageHeader title={t('savedTitle')} description={t('savedDesc')}/><div className="saved-tabs"><div><h2>Saved researchers <Badge>{people.length}</Badge></h2>{people.length?<div className="researcher-grid">{people.map(p=><ResearcherCard key={p.id} person={p} onShow={onShow} onConnect={()=>onNavigate('requests')} saved={true} toggleSaved={toggleSaved} showFit={false}/>)}</div>:<EmptyResults title="No saved researchers" action={()=>onNavigate('discover')} actionText="Discover people"/>}</div><div><h2>Saved opportunities <Badge>{opportunities.length}</Badge></h2>{opportunities.length?<div className="opportunity-grid">{opportunities.map(o=><OpportunityCard key={o.id} item={o} mode={mode} t={t} lang={lang} onShow={onShowOpportunity} savedIds={[o.id]} toggleSaved={toggleSaved}/>)}</div>:<EmptyResults title="No saved opportunities" action={()=>onNavigate('opportunities')} actionText="Browse opportunities"/>}</div></div></>; }
function NotificationsPage({t,rows,setRows,navigate}) { const markAll=()=>setRows(r=>r.map(n=>({...n,read:true}))); return <><PageHeader title={t('notificationsTitle')} description={t('notificationsDesc')}><Button variant="outline" onClick={markAll} icon="check">Mark all read</Button></PageHeader><div className="notification-list panel">{rows.map(n=><button key={n.id} className={`notification-item ${n.read?'read':''}`} onClick={()=>{setRows(r=>r.map(x=>x.id===n.id?{...x,read:true}:x));navigate(n.type==='feedback'?'feedback':n.type==='project'?'projects':n.type==='request'?'requests':'matches');}}><span className={`notification-symbol tone-${n.type==='feedback'?'lilac':n.type==='project'?'blue':'sage'}`}><Icon name={n.type==='feedback'?'star':n.type==='project'?'calendar':'sparkles'}/></span><span className="notification-copy"><b>{n.title}</b><span>{n.text}</span><small>{n.time}</small></span>{!n.read&&<span className="unread-dot"/>}<Icon name="arrow-up-right" size={16}/></button>)}</div></>; }
function SettingsPage({t,lang,setLang,theme,setTheme,profileVisible,setProfileVisible,backendUser=false,isAdmin=false,profileVisibility,affiliationVerified=false,onUpdateProfileVisibility,emailAlerts,setEmailAlerts,matchAlerts,setMatchAlerts,projectReminders,setProjectReminders,compactMode,setCompactMode,notify}) {
  const backendVisibility = ({PRIVATE:'private',CAMPUS:'campus',PUBLIC:'public'})[profileVisibility] || 'private';
  const [visibilitySaving,setVisibilitySaving]=useState(false);
  const [visibilityError,setVisibilityError]=useState('');
  const changeBackendVisibility=async(event)=>{
    const requested=({private:'PRIVATE',campus:'CAMPUS',public:'PUBLIC'})[event.target.value];
    if(!requested||!onUpdateProfileVisibility)return;
    setVisibilitySaving(true);setVisibilityError('');
    try{await onUpdateProfileVisibility(requested);}
    catch(error){setVisibilityError(error?.message||'Profile visibility could not be updated.');}
    finally{setVisibilitySaving(false);}
  };
  return <><PageHeader title={t('settingsTitle')} description={t('settingsDesc')}/><div className="settings-layout"><aside className="settings-nav panel"><a href="#preferences" className="active"><Icon name="settings"/> Preferences</a><a href="#privacy"><Icon name="shield"/> Privacy & safety</a><a href="#notifications"><Icon name="bell"/> Notifications</a><a href="#accessibility"><Icon name="eye"/> Display & accessibility</a></aside><div className="settings-content"><section className="settings-card" id="preferences"><div className="settings-heading"><span className="settings-icon"><Icon name="globe"/></span><div><h2>Preferences</h2><p>Make Research Gate feel familiar and comfortable.</p></div></div><div className="setting-row"><div><b>{t('language')}</b><small>Choose your interface language. Some prototype copy remains English.</small></div><select value={lang} onChange={e=>setLang(e.target.value)}><option value="en">English</option><option value="bn">বাংলা</option></select></div><div className="setting-row"><div><b>{t('appearance')}</b><small>Choose light or dark theme; your preference stays in this browser.</small></div><div className="appearance-options"><button className={theme==='light'?'active':''} onClick={event=>applyThemeWithRipple('light',setTheme,event)}><Icon name="sun"/> Light</button><button className={theme==='dark'?'active':''} onClick={event=>applyThemeWithRipple('dark',setTheme,event)}><Icon name="moon"/> Dark</button></div></div><div className="setting-row"><div><b>Compact interface</b><small>Reduce spacing in lists and tables.</small></div><Toggle checked={compactMode} onChange={setCompactMode} label="Compact interface"/></div></section><section className="settings-card" id="privacy"><div className="settings-heading"><span className="settings-icon"><Icon name="shield"/></span><div><h2>{t('privacy')}</h2><p>Decide who can discover your profile and what others can see.</p></div></div>{isAdmin?<div className="setting-row"><div><b>Researcher profile visibility</b><small>Admin accounts use the institutional operations workspace and do not need researcher-profile visibility settings.</small></div><Badge>Not applicable</Badge></div>:<div className="setting-row"><div><b>{t('visibility')}</b><small>{backendUser?'This privacy setting is stored by your authenticated researcher-profile API. CAMPUS visibility requires a current, verified DIU affiliation.':'Local preview preference only; sign in to persist profile visibility on the backend.'}</small></div>{backendUser?<div className="setting-control-stack"><select value={backendVisibility} disabled={visibilitySaving} onChange={changeBackendVisibility} aria-label="Profile visibility"><option value="public">Public profile</option><option value="campus" disabled={!affiliationVerified}>Verified university members</option><option value="private">Private</option></select><Badge tone="good">{visibilitySaving?'Saving…':`Backend · ${profileVisibility||'PRIVATE'}`}</Badge>{visibilityError&&<small className="setting-visibility-error" role="alert">{visibilityError}</small>}</div>:<select value={profileVisible} onChange={e=>setProfileVisible(e.target.value)}><option value="public">Public profile</option><option value="campus" disabled={!affiliationVerified}>Verified university members</option><option value="private">Private</option></select>}</div>}<div className="setting-row"><div><b>Profile contact information</b><small>{backendUser?'The researcher discovery API does not expose account email addresses. Connection-based contact sharing is not implemented yet.':'Contact sharing is a local preview concept.'}</small></div><Badge tone="good">{backendUser?'Not exposed by API':'Preview'}</Badge></div><div className="setting-row"><div><b>AI processing</b><small>Unpublished research and CVs are not sent to an AI service in this mock prototype.</small></div><Badge>Not connected</Badge></div></section><section className="settings-card" id="notifications"><div className="settings-heading"><span className="settings-icon"><Icon name="bell"/></span><div><h2>{t('notifications')}</h2><p>{backendUser?'Backend-managed affiliation email notifications and local prototype preferences.':'Choose which updates you want to receive in this local preview.'}</p></div></div>{backendUser?<><div className="setting-row"><div><b>Major decisions · Email + in-app</b><small>Applications, collaboration invitations, affiliation decisions and significant project decisions are saved in your inbox and queued through the existing transactional email outbox.</small></div><Badge tone="good">Both channels</Badge></div><div className="setting-row"><div><b>Routine activity · In-app only</b><small>New messages, milestone activity and routine task, responsibility or contribution edits appear in your notification inbox without sending a separate email. Material assignment, decision and status changes still use both channels.</small></div><Badge tone="good">In-app</Badge></div><div className="rc-feature-alert rc-feature-alert-info"><span>Notification read state is private to your account. Email delivery remains server-managed; marking an in-app notification as read does not affect email delivery.</span></div></>:<><div className="setting-row"><div><b>{t('emailAlerts')}</b><small>Local preview preference; not saved to your account.</small></div><Toggle checked={emailAlerts} onChange={setEmailAlerts} label={t('emailAlerts')}/></div><div className="setting-row"><div><b>{t('matchAlerts')}</b><small>Local preview preference; no backend matching-alert service is connected.</small></div><Toggle checked={matchAlerts} onChange={setMatchAlerts} label={t('matchAlerts')}/></div><div className="setting-row"><div><b>{t('projectReminders')}</b><small>Local preview preference; no backend project-reminder service is connected.</small></div><Toggle checked={projectReminders} onChange={setProjectReminders} label={t('projectReminders')}/></div></>}</section><div className="settings-save"><span><Icon name="check-circle" size={16}/> {backendUser?'Language, theme and display preferences are saved in this browser.':'Preferences update in this local preview.'}</span><Button icon="check" onClick={()=>notify(t('preferencesSaved'))}>{t('preferencesSaved')}</Button></div></div></div></>;
}

function AdminOverviewPage({t,verifications,reports,opportunities,users,navigate}) {
  const pending=verifications.filter(v=>v.status==='Pending').length;
  const openReports=reports.filter(r=>r.status==='Open'||r.status==='Under review').length;
  const activeOpps=opportunities.filter(o=>o.status==='Open').length;
  const students=users.filter(u=>u.role==='Student').length;
  const faculty=users.filter(u=>u.role==='Faculty').length;
  const adminUsers=users.filter(u=>u.role==='Admin').length;
  const memberData=[
    {label:'Students',value:students,color:RG_CHART_COLORS.violet},
    {label:'Faculty',value:faculty,color:RG_CHART_COLORS.cyan},
    {label:'Admins',value:adminUsers,color:RG_CHART_COLORS.orange}
  ];
  const queueData=[
    {label:'Verifications',value:pending,color:RG_CHART_COLORS.violet},
    {label:'Reports & appeals',value:openReports,color:RG_CHART_COLORS.red},
    {label:'Open opportunities',value:activeOpps,color:RG_CHART_COLORS.green}
  ];
  const opportunityStages=[
    {label:'Open',shortLabel:'Open',value:opportunities.filter(o=>o.status==='Open').length,color:RG_CHART_COLORS.violet},
    {label:'Paused',shortLabel:'Paused',value:opportunities.filter(o=>o.status==='Paused').length,color:RG_CHART_COLORS.orange},
    {label:'Filled',shortLabel:'Filled',value:opportunities.filter(o=>o.status==='Filled').length,color:RG_CHART_COLORS.cyan},
    {label:'Completed',shortLabel:'Done',value:opportunities.filter(o=>o.status==='Completed').length,color:RG_CHART_COLORS.green},
    {label:'Cancelled',shortLabel:'Cancel',value:opportunities.filter(o=>o.status==='Cancelled').length,color:RG_CHART_COLORS.red}
  ];
  return <>
    <PageHeader eyebrow="INSTITUTIONAL OPERATIONS" title="Administration overview" description="Monitor the research community, review queues and opportunity activity from one organized workspace.">
      <Badge tone="neutral"><Icon name="shield" size={13}/> Operations console</Badge>
      <Button variant="outline" icon="download" onClick={()=>window.print()}>Export overview</Button>
    </PageHeader>
    <div className="stats-grid rg-admin-kpi-grid">
      <StatCard icon="users" label={t('totalMembers')} value={users.length} change="Prototype community" tone="violet" indicator="single" indicatorColor={RG_CHART_COLORS.violet}/>
      <StatCard icon="book" label={t('liveOpps')} value={activeOpps} change="Open opportunities" tone="cyan" indicator="bars" indicatorColor={RG_CHART_COLORS.violet}/>
      <StatCard icon="folder" label="Active projects" value="3" change="Sample workspace data" tone="green" indicator="ring" indicatorColor={RG_CHART_COLORS.slate}/>
      <StatCard icon="shield" label={t('reviewsNeeded')} value={pending} change="Affiliation checks" tone="orange" indicator="line" indicatorColor={RG_CHART_COLORS.green}/>
      <StatCard icon="alert" label={t('activeReports')} value={openReports} change="Reports & appeals" tone="red" indicator="mix"/>
    </div>
    <div className="rg-dashboard-chart-grid rg-admin-chart-grid">
      <DonutAnalyticsPanel title="Community members" subtitle="Current member mix by role" data={memberData} centerValue={users.length} centerLabel="members" footnote="Sample admin directory · not a live institutional count."/>
      <DonutAnalyticsPanel title="Trust & safety queue" subtitle="Items that may need administrator attention" data={queueData} centerValue={queueData.reduce((sum,item)=>sum+item.value,0)} centerLabel="items" footnote="Queue values come from the local admin prototype."/>
      <VerticalBarsPanel title="Opportunity status" subtitle="Published opportunity lifecycle" items={opportunityStages} footnote="Status distribution from sample opportunities."/>
    </div>
    <div className="admin-priority-grid">
      <section className="panel"><div className="panel-heading"><div><div className="eyebrow">NEXT BEST ACTION</div><h2>Trust & safety queue</h2></div><Badge tone="warning">{pending+openReports} items</Badge></div><div className="admin-task-list"><button onClick={()=>navigate('admin-verification')}><span className="task-icon tone-amber"><Icon name="shield"/></span><span><b>{pending} affiliations to review</b><small>Confirm current university status before displaying a verified badge.</small></span><Icon name="arrow-right"/></button><button onClick={()=>navigate('admin-reports')}><span className="task-icon tone-rose"><Icon name="alert"/></span><span><b>{openReports} reports or appeals need attention</b><small>Review evidence and follow the moderation policy.</small></span><Icon name="arrow-right"/></button><button onClick={()=>navigate('admin-opportunities')}><span className="task-icon tone-cyan"><Icon name="book"/></span><span><b>Review opportunities</b><small>Check duplicate, misleading or inappropriate listings.</small></span><Icon name="arrow-right"/></button></div></section>
      <section className="panel admin-health"><div className="panel-heading"><div><div className="eyebrow">COMMUNITY HEALTH</div><h2>Trust indicators</h2></div><Icon name="trending"/></div><div className="health-metric"><div><span>Profiles verified</span><b>82%</b></div><i><span style={{width:'82%',background:RG_CHART_COLORS.violet}}/></i></div><div className="health-metric"><div><span>Opportunities with complete requirements</span><b>75%</b></div><i><span style={{width:'75%',background:RG_CHART_COLORS.cyan}}/></i></div><div className="health-metric"><div><span>Projects with contribution records</span><b>64%</b></div><i><span style={{width:'64%',background:RG_CHART_COLORS.green}}/></i></div><div className="admin-health-note"><Icon name="info" size={15}/> Illustrative indicators only. Analytics API is not connected.</div></section>
    </div>
    <section className="panel admin-recent"><SectionTitle title="Latest audit activity" caption="Every moderation and verification decision should be traceable." action={()=>navigate('admin-audit')} actionText="Open audit log"/><div className="audit-preview"><div><Badge tone="good">Success</Badge><span>Opportunity published</span><small>Arif Hasan · Today, 9:08 AM</small></div><div><Badge tone="warning">Review</Badge><span>Feedback appeal opened</span><small>Researcher · Yesterday</small></div><div><Badge tone="good">Success</Badge><span>Profile affiliation confirmed</span><small>Admin reviewer · Nov 13</small></div></div></section>
  </>;
}
function AdminAnalyticsDashboard({queue,loading=false,users=[],opportunities=[],reports=[],navigate,lang='en'}) {
  const bn=lang==='bn';
  const pending=Number(queue?.totalElements||0);
  const loaded=(queue?.items||[]).length;
  const students=users.filter(user=>user.role==='Student').length;
  const faculty=users.filter(user=>user.role==='Faculty').length;
  const admins=users.filter(user=>user.role==='Admin').length;
  const openReports=reports.filter(report=>report.status==='Open'||report.status==='Under review').length;
  const activeOpps=opportunities.filter(item=>item.status==='Open').length;
  const memberData=[
    {label:'Students',value:students,color:RG_CHART_COLORS.violet},
    {label:'Faculty',value:faculty,color:RG_CHART_COLORS.cyan},
    {label:'Admins',value:admins,color:RG_CHART_COLORS.orange}
  ];
  const queueData=[
    {label:bn?'এই পৃষ্ঠায়':'Loaded on this page',value:loaded,color:RG_CHART_COLORS.violet},
    {label:bn?'পরবর্তী পৃষ্ঠাগুলোতে':'Across other pages',value:Math.max(0,pending-loaded),color:RG_CHART_COLORS.slate}
  ];
  const opportunityStages=[
    {label:'Open',shortLabel:'Open',value:opportunities.filter(item=>item.status==='Open').length,color:RG_CHART_COLORS.violet},
    {label:'Paused',shortLabel:'Paused',value:opportunities.filter(item=>item.status==='Paused').length,color:RG_CHART_COLORS.orange},
    {label:'Filled',shortLabel:'Filled',value:opportunities.filter(item=>item.status==='Filled').length,color:RG_CHART_COLORS.cyan},
    {label:'Completed',shortLabel:'Done',value:opportunities.filter(item=>item.status==='Completed').length,color:RG_CHART_COLORS.green},
    {label:'Cancelled',shortLabel:'Cancel',value:opportunities.filter(item=>item.status==='Cancelled').length,color:RG_CHART_COLORS.red}
  ];
  return <>
    <div className="rg-admin-analytics-intro">
      <div><span className="eyebrow">{bn?'ড্যাশবোর্ড অ্যানালিটিক্স':'INSTITUTIONAL ANALYTICS'}</span><h2>{bn?'কমিউনিটি ও অপারেশনস':'Community & operations at a glance'}</h2><p>{bn?'Live verification queue এবং পূর্বের dashboard analytics একই জায়গায় দেখুন।':'The restored dashboard combines live verification workload with the original prototype analytics.'}</p></div>
      <span className="rg-analytics-disclaimer"><Icon name="info" size={14}/>{bn?'Sample metrics স্পষ্টভাবে চিহ্নিত':'Sample metrics are clearly labelled'}</span>
    </div>
    <div className="stats-grid rg-admin-kpi-grid">
      <StatCard icon="shield" label={bn?'অপেক্ষমাণ ID-card review':'Pending ID-card reviews'} value={loading?'—':pending} change={bn?'Live protected API queue':'Live protected API queue'} tone="orange" indicator="line" indicatorColor={RG_CHART_COLORS.orange}/>
      <StatCard icon="users" label={bn?'কমিউনিটি সদস্য':'Community members'} value={users.length} change={bn?'Sample directory · live নয়':'Sample directory · not live'} tone="violet" indicator="single" indicatorColor={RG_CHART_COLORS.violet}/>
      <StatCard icon="book" label={bn?'Open opportunities':'Open opportunities'} value={activeOpps} change={bn?'Sample data · live নয়':'Sample data · not live'} tone="cyan" indicator="bars" indicatorColor={RG_CHART_COLORS.cyan}/>
      <StatCard icon="folder" label={bn?'Active projects':'Active projects'} value="3" change={bn?'Sample data · API নেই':'Sample data · no API yet'} tone="green" indicator="ring" indicatorColor={RG_CHART_COLORS.green}/>
      <StatCard icon="alert" label={bn?'Open reports':'Open reports'} value={openReports} change={bn?'Sample data · API নেই':'Sample data · no API yet'} tone="red" indicator="mix"/>
    </div>
    <div className="rg-dashboard-chart-grid rg-admin-chart-grid">
      <DonutAnalyticsPanel sourceLabel="Live" title={bn?'Affiliation review queue':'Affiliation review queue'} subtitle={bn?'Pending submission-এর page অনুযায়ী বিভাজন':'Pending submissions split by the currently loaded page'} data={queueData} centerValue={loading?'—':pending} centerLabel={bn?'pending':'pending'} footnote={bn?'Protected Admin API-এর totalElements এবং বর্তমান page থেকে হিসাব করা।':'Live protected Admin API: totalElements split into records on this page and other pages.'}/>
      <DonutAnalyticsPanel title={bn?'কমিউনিটি সদস্য':'Community members'} subtitle={bn?'Role অনুযায়ী sample directory':'Sample directory composition by role'} data={memberData} centerValue={users.length} centerLabel="members" footnote={bn?'Illustrative sample data; এটি live institutional count নয়।':'Illustrative sample data only; this is not a live institutional count.'}/>
      <VerticalBarsPanel title={bn?'Opportunity status':'Opportunity status'} subtitle={bn?'Published opportunity lifecycle':'Published opportunity lifecycle'} items={opportunityStages} footnote={bn?'Prototype opportunity list থেকে sample distribution; backend analytics API এখনো নেই।':'Sample distribution from prototype opportunities; no backend analytics API is available yet.'}/>
    </div>
    <div className="admin-priority-grid rg-admin-priority-grid">
      <section className="panel">
        <div className="panel-heading"><div><div className="eyebrow">{bn?'পরবর্তী করণীয়':'NEXT BEST ACTION'}</div><h2>{bn?'Trust & safety workflow':'Trust & safety workflow'}</h2></div><Badge tone="warning">{pending} {bn?'pending':'pending'}</Badge></div>
        <div className="admin-task-list">
          <button type="button" onClick={()=>navigate('admin-verification')}><span className="task-icon tone-amber"><Icon name="shield"/></span><span><b>{pending} {bn?'টি affiliation review অপেক্ষমাণ':'affiliation review(s) awaiting review'}</b><small>{bn?'Private ID-card দেখুন এবং reason-সহ সিদ্ধান্ত নিন।':'Inspect the private ID card and record a reasoned approval or rejection.'}</small></span><Icon name="arrow-right"/></button>
          <button type="button" onClick={()=>navigate('admin-audit')}><span className="task-icon tone-violet"><Icon name="clipboard"/></span><span><b>{bn?'Verification audit history':'Verification audit history'}</b><small>{bn?'এই session-এ queue-তে দেখা case-এর per-record audit দেখুন।':'Inspect per-record audit history for cases discovered in this session.'}</small></span><Icon name="arrow-right"/></button>
          <button type="button" disabled className="rg-admin-unavailable-task"><span className="task-icon tone-rose"><Icon name="alert"/></span><span><b>{bn?'Reports ও appeals':'Reports & appeals'}</b><small>{bn?'Backend moderation API এখনো implement হয়নি।':'Backend moderation API is not implemented yet.'}</small></span><Badge>Unavailable</Badge></button>
          <button type="button" onClick={()=>navigate('admin-opportunities')}><span className="task-icon tone-cyan"><Icon name="book"/></span><span><b>{bn?'Opportunity moderation':'Opportunity moderation'}</b><small>{bn?'কারণসহ hide, restore ও soft-remove করুন এবং audit history দেখুন।':'Hide, restore or soft-remove opportunities with a reason and review the audit history.'}</small></span><Icon name="arrow-right"/></button>
        </div>
      </section>
      <section className="panel admin-health">
        <div className="panel-heading"><div><div className="eyebrow">{bn?'কমিউনিটি হেলথ':'COMMUNITY HEALTH'}</div><h2>{bn?'Network snapshot':'Network snapshot'}</h2></div><Icon name="trending"/></div>
        <div className="health-metric"><div><span>{bn?'Profiles verified':'Profiles verified'}</span><b>82%</b></div><i><span style={{width:'82%',background:RG_CHART_COLORS.violet}}/></i></div>
        <div className="health-metric"><div><span>{bn?'Complete opportunity requirements':'Opportunities with complete requirements'}</span><b>75%</b></div><i><span style={{width:'75%',background:RG_CHART_COLORS.cyan}}/></i></div>
        <div className="health-metric"><div><span>{bn?'Contribution record-সহ project':'Projects with contribution records'}</span><b>64%</b></div><i><span style={{width:'64%',background:RG_CHART_COLORS.green}}/></i></div>
        <div className="admin-health-note"><Icon name="info" size={15}/>{bn?'এগুলো illustrative sample indicator; live institutional analytics নয়।':'Illustrative sample indicators only. No institutional analytics endpoint is connected.'}</div>
      </section>
    </div>
  </>;
}

function AdminTable({headers,children}) { return <div className="table-wrap"><table className="admin-table"><thead><tr>{headers.map(h=><th key={h}>{h}</th>)}</tr></thead><tbody>{children}</tbody></table></div>; }
function VerificationPage({t,rows,onDecision}) { return <><PageHeader title={t('verification')} description="Verify current university affiliation before awarding a trusted identity badge."/><div className="queue-summary"><div><b>{rows.filter(r=>r.status==='Pending').length}</b><span>Awaiting review</span></div><div><b>{rows.filter(r=>r.status==='Approved').length}</b><span>Approved</span></div><div><b>{rows.filter(r=>r.status==='Rejected').length}</b><span>Not approved</span></div><p><Icon name="shield" size={15}/> University email is one signal—not proof of current faculty status.</p></div><section className="panel admin-panel"><div className="panel-heading"><div><h2>Affiliation claims</h2><p>Review evidence and record a reason for any rejection.</p></div><Badge>{rows.filter(r=>r.status==='Pending').length} pending</Badge></div><AdminTable headers={['Person','Claim type','Evidence submitted','Submitted','Status','Decision']} >{rows.map(r=><tr key={r.id}><td><div className="table-person"><Avatar initials={r.initials} color={r.color}/><span><b>{r.name}</b><small>{r.dept}</small></span></div></td><td>{r.kind}</td><td><span className="evidence-text"><Icon name="file" size={14}/>{r.docs}</span></td><td>{r.submitted}</td><td><Badge tone={r.status==='Approved'?'good':r.status==='Rejected'?'warning':'neutral'} dot>{r.status}</Badge></td><td>{r.status==='Pending'?<div className="table-actions"><button className="table-approve" title="Approve claim" onClick={()=>onDecision(r.id,'Approved')}><Icon name="check" size={15}/></button><button className="table-reject" title="Reject claim" onClick={()=>onDecision(r.id,'Rejected')}><Icon name="x" size={15}/></button></div>:<span className="muted-cell">Recorded</span>}</td></tr>)}</AdminTable></section></>; }
function ReportsPage({t,rows,onDecision}) { return <><PageHeader title={t('reports')} description="Handle reports, feedback disputes and appeals with a consistent, reviewable process."/><div className="report-policy"><Icon name="shield" size={20}/><div><b>Review evidence, not popularity.</b><p>Do not adjudicate a report solely from ratings. Preserve confidentiality, record the reason for decisions and provide an appeal route.</p></div></div><div className="report-list">{rows.map(r=><article key={r.id} className={`report-card ${r.priority==='High'?'high-priority':''}`}><div className="report-symbol"><Icon name={r.subject.toLowerCase().includes('feedback')?'message':'alert'} size={20}/></div><div className="report-main"><div className="report-heading"><h3>{r.subject}</h3><Badge tone={r.priority==='High'?'warning':'neutral'}>{r.priority} priority</Badge><Badge tone={r.status==='Resolved'?'good':r.status==='Dismissed'?'neutral':'warning'} dot>{r.status}</Badge></div><div className="report-target">Target <b>{r.target}</b> · Submitted by {r.by} · {r.date}</div><p>{r.reason}</p><div className="report-foot"><button className="text-action" onClick={()=>onDecision(r.id,'Under review')}>Keep under review</button><div className="table-actions-wide"><Button icon="x" size="sm" variant="outline" onClick={()=>onDecision(r.id,'Dismissed')}>{t('dismiss')}</Button><Button icon="check" size="sm" onClick={()=>onDecision(r.id,'Resolved')}>{t('resolve')}</Button></div></div></div></article>)}</div></>; }
function UsersPage({t,rows,setRows,query,setQuery,notify}) { const [role,setRole]=useState('All roles'); const visible=rows.filter(u=>(`${u.name} ${u.email} ${u.dept}`.toLowerCase().includes(query.toLowerCase()))&&(role==='All roles'||u.role===role)); const toggleStatus=(id)=>{setRows(old=>old.map(u=>u.id===id?{...u,status:u.status==='Restricted'?'Verified':'Restricted'}:u));notify('Account status updated in mock data.');}; return <><PageHeader title={t('users')} description="Review account status and affiliation flags. Restriction decisions need documented reasons."/><div className="admin-toolbar"><label className="top-search page-search"><Icon name="search"/><input aria-label={t('searchUsers')} value={query} onChange={e=>setQuery(e.target.value)} placeholder={t('searchUsers')}/>{query&&<button type="button" className="ui-search-clear" aria-label="Clear search" onClick={()=>setQuery('')}><Icon name="x" size={14}/></button>}</label><select value={role} onChange={e=>setRole(e.target.value)}><option>All roles</option><option>Student</option><option>Faculty</option></select><Button variant="outline" icon="download" onClick={()=>notify('User list export is a mock action.')}>Export</Button></div><section className="panel admin-panel"><AdminTable headers={['Researcher','Affiliation','Role','Joined','Status','Account action']}>{visible.map(u=><tr key={u.id}><td><div className="table-person"><Avatar initials={u.initials} color={u.color}/><span><b>{u.name}</b><small>{u.email}</small></span></div></td><td>{u.dept}</td><td><Badge tone={u.role==='Faculty'?'blue':'neutral'}>{u.role}</Badge></td><td>{u.joined}</td><td><Badge tone={u.status==='Verified'?'good':u.status==='Restricted'?'warning':'neutral'} dot>{u.status}</Badge></td><td><button className={`text-action ${u.status==='Restricted'?'restore-action':'restrict-action'}`} onClick={()=>toggleStatus(u.id)}>{u.status==='Restricted'?'Restore access':'Restrict account'} <Icon name={u.status==='Restricted'?'check':'shield'} size={14}/></button></td></tr>)}</AdminTable>{!visible.length&&<EmptyResults title={t('noResults')}/>}</section></>; }
function AdminOpportunitiesPage({t,items,setItems,notify}) { const [filter,setFilter]=useState('All'); return <><PageHeader title={t('reviewOpps')} description="Moderate public listings for accuracy, duplicates, appropriate scope and safety."/><div className="segmented-tabs">{['All','Open','Paused','Filled','Completed'].map(x=><button key={x} className={filter===x?'active':''} onClick={()=>setFilter(x)}>{x}</button>)}</div><div className="admin-opp-list">{items.filter(o=>filter==='All'||o.status===filter).map(o=><article key={o.id} className="admin-opp-row"><div className={`opportunity-row-icon tone-${o.color}`}><Icon name="book"/></div><div className="admin-opp-main"><div className="admin-opp-title"><b>{o.title}</b><Badge tone={o.status==='Open'?'good':'neutral'}>{o.status}</Badge><Badge tone={o.verified?'good':'warning'}>{o.verified?'Verified lead':'Needs verification'}</Badge></div><p>{o.creator} · {o.department} · {o.applicants} applicants</p><small>{o.description}</small></div><div className="admin-opp-actions"><select value={o.status} onChange={e=>{setItems(old=>old.map(x=>x.id===o.id?{...x,status:e.target.value}:x));notify('Opportunity status updated in mock data.');}} aria-label={`Status of ${o.title}`}><option>Open</option><option>Paused</option><option>Filled</option><option>Completed</option></select><button className="icon-button" onClick={()=>notify(`Moderation details for ${o.title} (mock).`)}><Icon name="more"/></button></div></article>)}</div></>; }
function TaxonomyPage({t,topics,setTopics,notify}) { const [newTopic,setNewTopic]=useState(''); return <><PageHeader title={t('taxonomy')} description="Maintain consistent tags for research interests, skills and project types."/><section className="panel taxonomy-panel"><div className="panel-heading"><div><h2>Canonical research topics</h2><p>Normalized tags make search and explainable matching more consistent.</p></div><Badge>{topics.length} topics</Badge></div><form className="taxonomy-add" onSubmit={e=>{e.preventDefault();const n=newTopic.trim();if(!n||topics.some(t=>t.toLowerCase()===n.toLowerCase())){notify('Enter a new, unique topic.');return;}setTopics(old=>[...old,n]);setNewTopic('');notify('Topic added to mock taxonomy.');}}><input value={newTopic} onChange={e=>setNewTopic(e.target.value)} placeholder="Add a research topic…" aria-label="New research topic"/><Button type="submit" icon="plus">Add topic</Button></form><div className="taxonomy-grid">{topics.map((topic,i)=><div className="taxonomy-chip" key={topic}><span className="taxonomy-index">{String(i+1).padStart(2,'0')}</span><b>{topic}</b><span className="taxonomy-count">{[12,9,7,6,8,5,4,10,7][i%9]} profiles</span><button className="icon-button small" aria-label={`Remove ${topic}`} onClick={()=>{setTopics(old=>old.filter(x=>x!==topic));notify('Topic removed in mock taxonomy.');}}><Icon name="x" size={14}/></button></div>)}</div><div className="taxonomy-note"><Icon name="info" size={16}/> Removing a topic from taxonomy should not erase historical project records. The production system should archive unused tags, rather than destructively changing existing evidence.</div></section></>; }
function AuditPage({t,rows,query,setQuery}) { const filtered=rows.filter(r=>`${r.action} ${r.actor} ${r.target} ${r.status}`.toLowerCase().includes(query.toLowerCase())); return <><PageHeader title={t('audit')} description="A reviewable record of administrative and trust-related actions."/><div className="audit-safety-note"><Icon name="shield" size={18}/><span><b>Audit integrity</b><small>Production audit events should be append-only, access-controlled, time-stamped and scrubbed of passwords, tokens and private message content.</small></span><Badge tone="good">Read-only view</Badge></div><div className="admin-toolbar"><label className="top-search page-search"><Icon name="search"/><input aria-label="Search audit log" value={query} onChange={e=>setQuery(e.target.value)} placeholder="Search action, actor or target…"/>{query&&<button type="button" className="ui-search-clear" aria-label="Clear search" onClick={()=>setQuery('')}><Icon name="x" size={14}/></button>}</label><Button variant="outline" icon="download" onClick={()=>window.print()}>Export visible rows</Button></div><section className="panel admin-panel"><AdminTable headers={['Action','Actor','Target','Time','Result']}>{filtered.map(r=><tr key={r.id}><td><b>{r.action}</b></td><td>{r.actor}</td><td>{r.target}</td><td>{r.time}</td><td><Badge tone={r.status==='Success'?'good':r.status==='Review'?'warning':'neutral'} dot>{r.status}</Badge></td></tr>)}</AdminTable>{!filtered.length&&<EmptyResults title={t('noResults')}/>}</section></>; }

function ResearcherProfilePage({profile,availability,initialDisplayName='',profileMissing=false,saving=false,onSaveProfile,onSaveAvailability,lang='en'}) {
  const isBn=lang==='bn';
  const splitValues=(value)=>String(value||'').split(/[\n,]/).map(v=>v.trim()).filter(Boolean);
  const [form,setForm]=useState({
    displayName:profile?.displayName||initialDisplayName||'',
    biography:profile?.biography||'',
    avatarUrl:profile?.avatarUrl||'',
    fieldsOfInterest:(profile?.fieldsOfInterest||[]).join('\n'),
    workingAreas:(profile?.workingAreas||[]).join('\n'),
    skills:(profile?.skills||[]).join('\n'),
    researchGoals:(profile?.researchGoals||[]).join('\n'),
    researchMethods:(profile?.researchMethods||[]).join('\n'),
    researchTools:(profile?.researchTools||[]).join('\n'),
  });
  const [timezone,setTimezone]=useState(availability?.availabilityTimezone||'Asia/Dhaka');
  const [slots,setSlots]=useState(availability?.slots||[]);
  const [profileError,setProfileError]=useState('');
  const [availabilityError,setAvailabilityError]=useState('');
  const [savedProfile,setSavedProfile]=useState(false);

  useEffect(()=>{
    setForm({
      displayName:profile?.displayName||initialDisplayName||'',
      biography:profile?.biography||'',
      avatarUrl:profile?.avatarUrl||'',
      fieldsOfInterest:(profile?.fieldsOfInterest||[]).join('\n'),
      workingAreas:(profile?.workingAreas||[]).join('\n'),
      skills:(profile?.skills||[]).join('\n'),
      researchGoals:(profile?.researchGoals||[]).join('\n'),
      researchMethods:(profile?.researchMethods||[]).join('\n'),
      researchTools:(profile?.researchTools||[]).join('\n'),
    });
    setSavedProfile(Boolean(profile));
  },[profile,initialDisplayName]);
  useEffect(()=>{
    setTimezone(availability?.availabilityTimezone||'Asia/Dhaka');
    setSlots(availability?.slots||[]);
  },[availability]);

  const updateField=(key,value)=>setForm(old=>({...old,[key]:value}));
  const submitProfile=async(event)=>{
    event.preventDefault();setProfileError('');
    const payload={
      displayName:form.displayName.trim(),
      biography:form.biography.trim()||null,
      avatarUrl:form.avatarUrl.trim(),
      fieldsOfInterest:splitValues(form.fieldsOfInterest),
      workingAreas:splitValues(form.workingAreas),
      skills:splitValues(form.skills),
      researchGoals:splitValues(form.researchGoals),
      researchMethods:splitValues(form.researchMethods),
      researchTools:splitValues(form.researchTools),
    };
    try{await onSaveProfile(payload);setSavedProfile(true);}
    catch(error){setProfileError(error?.message||'Profile could not be saved.');}
  };
  const submitAvailability=async(event)=>{
    event.preventDefault();setAvailabilityError('');
    try{await onSaveAvailability({availabilityTimezone:timezone.trim(),slots:slots.map(slot=>({dayOfWeek:slot.dayOfWeek,startTime:slot.startTime,endTime:slot.endTime}))});}
    catch(error){setAvailabilityError(error?.message||'Availability could not be saved.');}
  };
  const addSlot=()=>setSlots(old=>[...old,{dayOfWeek:'MONDAY',startTime:'10:00',endTime:'12:00'}]);
  const changeSlot=(index,key,value)=>setSlots(old=>old.map((slot,i)=>i===index?{...slot,[key]:value}:slot));
  const removeSlot=(index)=>setSlots(old=>old.filter((_,i)=>i!==index));
  const fieldLabels=[
    ['fieldsOfInterest',isBn?'গবেষণার আগ্রহ':'Research interests','e.g. Machine Learning, Medical AI'],
    ['workingAreas',isBn?'বর্তমান কাজের ক্ষেত্র':'Current working areas','e.g. Image classification, NLP'],
    ['skills',isBn?'দক্ষতা':'Skills','e.g. Python, PyTorch, Java'],
    ['researchGoals',isBn?'গবেষণার লক্ষ্য':'Research goals','One goal per line'],
    ['researchMethods',isBn?'গবেষণা পদ্ধতি':'Research methods','e.g. Experimental research, Statistical analysis'],
    ['researchTools',isBn?'গবেষণার টুল':'Research tools','e.g. Python, SPSS, MATLAB'],
  ];
  return <div className="rg-profile-page">
    <div className="rg-profile-heading">
      <div><span className="rg-profile-eyebrow">RESEARCHER IDENTITY</span><h1>{isBn?'আমার গবেষক প্রোফাইল':'My research profile'}</h1><p>{isBn?'আপনার গবেষণার আগ্রহ, দক্ষতা, লক্ষ্য এবং সময়ের তথ্য সংরক্ষণ করুন।':'Manage the research information used to represent your interests, strengths and availability.'}</p></div>
      <Badge tone={profile?'good':'warning'} dot>{profile?(isBn?'প্রোফাইল তৈরি':'Profile created'):(isBn?'প্রোফাইল প্রয়োজন':'Profile setup required')}</Badge>
    </div>
    {profileMissing&&<div className="rg-profile-onboarding-note"><Icon name="shield" size={18}/><div><b>{isBn?'আপনার DIU email-এর mailbox access যাচাই করা হয়েছে।':'Your DIU email mailbox access was verified.'}</b><p>{isBn?'এখন researcher profile তৈরি করুন। Email OTP mailbox access যাচাই করে; university affiliation আলাদাভাবে Admin review করেন।':'Create your researcher profile to continue. Email OTP verifies mailbox access; affiliation is reviewed separately.'}</p></div></div>}
    <form className="rg-profile-card" onSubmit={submitProfile}>
      <div className="rg-profile-card-head"><div><span className="rg-profile-step">01 / PROFILE</span><h2>{isBn?'গবেষণা পরিচিতি':'Research identity'}</h2><p>{isBn?'এখানকার তথ্য আপনার profile API-তে সংরক্ষিত হবে।':'These fields are saved through your authenticated researcher-profile API.'}</p></div><Icon name="user-round" size={22}/></div>
      {profileError&&<div className="rg-profile-error" role="alert">{profileError}</div>}
      <div className="rg-profile-form-grid">
        <label className="rg-profile-field rg-profile-field-wide"><span>{isBn?'প্রদর্শিত নাম':'Display name'} <b>*</b></span><input required maxLength={120} value={form.displayName} onChange={e=>updateField('displayName',e.target.value)} placeholder="Your name as researchers will see it"/></label>
        <label className="rg-profile-field rg-profile-field-wide"><span>{isBn?'সংক্ষিপ্ত পরিচিতি':'Biography'}</span><textarea rows="4" maxLength={2000} value={form.biography} onChange={e=>updateField('biography',e.target.value)} placeholder="Tell collaborators about your research background and interests…"/><small>{form.biography.length}/2000 characters</small></label>
        <label className="rg-profile-field rg-profile-field-wide"><span>{isBn?'প্রোফাইল ছবির URL':'Profile picture URL'}</span><input type="url" maxLength={1000} value={form.avatarUrl} onChange={e=>updateField('avatarUrl',e.target.value)} placeholder="https://example.com/your-photo.jpg"/><small>{isBn?'HTTPS image URL দিলে project team ও task assignment-এ ছবি দেখা যাবে।':'Use an HTTPS image URL. It will appear beside your name in project teams and task assignments.'}</small></label>
        {fieldLabels.map(([key,label,placeholder])=><label className="rg-profile-field" key={key}><span>{label}</span><textarea rows="3" maxLength={2600} value={form[key]} onChange={e=>updateField(key,e.target.value)} placeholder={placeholder}/><small>{isBn?'প্রতি লাইনে একটি item; কমা দিয়েও আলাদা করতে পারেন।':'One item per line or comma-separated · up to 20 items, 120 characters each'}</small></label>)}
      </div>
      <div className="rg-profile-form-footer"><span><Icon name="lock" size={15}/> {isBn?'নতুন প্রোফাইল private থাকবে।':'New profiles are private by default.'}</span><Button type="submit" disabled={saving||!form.displayName.trim()} icon="check">{saving?(isBn?'সংরক্ষণ হচ্ছে…':'Saving…'):(profile?'Update researcher profile':'Create researcher profile')}</Button></div>
    </form>
    {profile&&<form className="rg-profile-card rg-availability-card" onSubmit={submitAvailability}>
      <div className="rg-profile-card-head"><div><span className="rg-profile-step">02 / AVAILABILITY</span><h2>{isBn?'সাপ্তাহিক availability':'Weekly availability'}</h2><p>{isBn?'কোন দিন ও সময়ে collaboration করতে পারবেন তা জানান।':'Set recurring weekly time slots. Overlapping slots on the same day are rejected by the server.'}</p></div><Icon name="calendar-clock" size={22}/></div>
      {availabilityError&&<div className="rg-profile-error" role="alert">{availabilityError}</div>}
      <label className="rg-profile-field rg-timezone-field"><span>{isBn?'টাইমজোন':'Timezone'}</span><input value={timezone} maxLength={64} onChange={e=>setTimezone(e.target.value)} placeholder="Asia/Dhaka"/><small>Use an IANA timezone, for example Asia/Dhaka or Europe/London.</small></label>
      <div className="rg-slot-list">
        {slots.map((slot,index)=><div className="rg-slot-row" key={`${index}-${slot.dayOfWeek}`}>
          <label><span>{isBn?'দিন':'Day'}</span><select value={slot.dayOfWeek} onChange={e=>changeSlot(index,'dayOfWeek',e.target.value)}>{['MONDAY','TUESDAY','WEDNESDAY','THURSDAY','FRIDAY','SATURDAY','SUNDAY'].map(day=><option key={day} value={day}>{day.charAt(0)+day.slice(1).toLowerCase()}</option>)}</select></label>
          <label><span>{isBn?'শুরু':'Start'}</span><input type="time" value={slot.startTime} onChange={e=>changeSlot(index,'startTime',e.target.value)}/></label>
          <label><span>{isBn?'শেষ':'End'}</span><input type="time" value={slot.endTime} onChange={e=>changeSlot(index,'endTime',e.target.value)}/></label>
          <button type="button" className="rg-slot-remove" onClick={()=>removeSlot(index)} aria-label="Remove availability slot"><Icon name="trash" size={16}/></button>
        </div>)}
        {!slots.length&&<div className="rg-slots-empty"><Icon name="calendar" size={20}/><span>{isBn?'এখনো কোনো availability slot নেই।':'No weekly slots added yet.'}</span></div>}
      </div>
      <div className="rg-availability-actions"><Button type="button" variant="outline" icon="plus" onClick={addSlot} disabled={slots.length>=50}>Add time slot</Button><Button icon="check" type="submit" disabled={saving}>{saving?'Saving…':'Save availability'}</Button></div>
      <p className="rg-profile-footnote">Up to 50 slots. End time must be after start time. Adjacent slots are allowed; overlapping slots are not.</p>
    </form>}
  </div>;
}

function AuthScreen({type,t,lang,setLang,theme,setTheme,setAuthView,onAuthenticated,onDemoAccess,notify}) {
  const isBn=lang==='bn';
  const [stage,setStage]=useState(type==='signup'?'signup-email':type==='forgot'?'forgot-email':'login');
  const [error,setError]=useState('');
  const [notice,setNotice]=useState('');
  const [busy,setBusy]=useState(false);
  const [showPassword,setShowPassword]=useState(false);
  const [showConfirm,setShowConfirm]=useState(false);
  const [email,setEmail]=useState('');
  const [displayName,setDisplayName]=useState('');
  const [challengeId,setChallengeId]=useState('');
  const [otp,setOtp]=useState('');
  const [signupToken,setSignupToken]=useState('');
  const [username,setUsername]=useState('');
  const [password,setPassword]=useState('');
  const [confirm,setConfirm]=useState('');
  const [passwordResetToken,setPasswordResetToken]=useState('');
  const [newPassword,setNewPassword]=useState('');
  const [newPasswordConfirm,setNewPasswordConfirm]=useState('');
  const [signupAgreed,setSignupAgreed]=useState(false);
  const signup=stage.startsWith('signup-');
  const forgot=stage.startsWith('forgot-');
  const flowSteps = signup
    ? (isBn ? ['ইমেইল', 'যাচাই', 'অ্যাকাউন্ট'] : ['Email', 'Verify', 'Account'])
    : forgot ? (isBn ? ['ইমেইল', 'যাচাই', 'নতুন পাসওয়ার্ড'] : ['Email', 'Verify', 'New password']) : [];
  const flowIndex = signup
    ? ({'signup-email':0,'signup-verify':1,'signup-complete':2}[stage] ?? 0)
    : ({'forgot-email':0,'forgot-verify':1,'forgot-password':2}[stage] ?? 0);
  const copy=isBn?{
    brandSub:'DIU RESEARCH COLLABORATION NETWORK',back:'হোমে ফিরুন',eyebrow:'গবেষণা সহযোগিতার নেটওয়ার্ক',storyTitle:'ভালো গবেষণা, সঠিক মানুষের সঙ্গে।',storyText:'আপনার গবেষণার আগ্রহ, দক্ষতা ও লক্ষ্য অনুযায়ী শিক্ষার্থী ও শিক্ষকদের খুঁজুন। একসঙ্গে দল গড়ুন, কাজ এগিয়ে নিন।',pointOne:'বিভাগের বাইরে গবেষক খুঁজুন',pointTwo:'ব্যাখ্যাসহ সঠিক match দেখুন',pointThree:'অবদান ও সহযোগিতার ইতিহাস গড়ুন',storyFoot:'ইমেইল ownership যাচাই · গোপনীয়তা অগ্রাধিকার · manual affiliation review',loginEyebrow:'আপনার workspace-এ ফিরুন',signupEyebrow:'গবেষণা নেটওয়ার্কে যোগ দিন',loginTitle:'আবার স্বাগতম',loginDesc:'আপনার ResearchConnect account দিয়ে লগইন করুন। Role অনুযায়ী workspace খুলবে।',signupTitle:'Student account তৈরি করুন',signupDesc:'প্রথমে আপনার official DIU student email যাচাই করুন।',fullName:'পূর্ণ নাম',email:'DIU student email',emailHint:'Student email format: name###-##-####@diu.edu.bd — eligibility server যাচাই করবে।',username:'Username',usernameHint:'৩–৩০ অক্ষর; letter, number, dot, underscore বা hyphen।',password:'পাসওয়ার্ড',passwordHint:'কমপক্ষে ১২ অক্ষর; UTF-8-এ সর্বোচ্চ ৭২ bytes।',confirm:'পাসওয়ার্ড নিশ্চিত করুন',forgot:'পাসওয়ার্ড ভুলে গেছেন?',agree:'আমি Research Gate-এর community guidelines ও privacy notice পড়েছি।',requestOtp:'ইমেইলে OTP পাঠান',verifyOtp:'OTP যাচাই করুন',finishSignup:'অ্যাকাউন্ট তৈরি করুন',sendOtpAgain:'আবার OTP পাঠান',continueLogin:'লগইনে ফিরুন',switchLogin:'আগে থেকেই অ্যাকাউন্ট আছে?',switchSignup:'নতুন Research Gate ব্যবহারকারী?',signupAction:'লগইন করুন',loginAction:'Student account খুলুন',submitLogin:'লগইন করুন',demoTitle:'Faculty preview',demoFaculty:'Faculty UI preview খুলুন',demoNote:'এটি sample data-সহ local preview; real faculty account নয়। Admin access-এর জন্য backend-issued ADMIN account দিয়ে sign in করুন।',privacy:'আপনার profile visibility ও sharing preference আপনার নিয়ন্ত্রণে।',prototype:'Secure account access',passwords:'পাসওয়ার্ড দুটি মিলছে না।',required:'প্রয়োজনীয় তথ্য পূরণ করুন।',emailError:'একটি বৈধ DIU student email দিন।',passwordError:'পাসওয়ার্ডে কমপক্ষে ১২ অক্ষর এবং সর্বোচ্চ ৭২ UTF-8 bytes থাকতে হবে।',usernameError:'Username ৩–৩০ অক্ষর হতে হবে এবং অনুমোদিত character ব্যবহার করতে হবে।',termsError:'চালিয়ে যেতে community guidelines-এ সম্মতি দিন।',nameError:'আপনার পূর্ণ নাম লিখুন।',otpError:'সঠিক ৬ সংখ্যার OTP লিখুন।',invalidOtp:'OTP যাচাই হয়নি। কোডটি পরীক্ষা করে আবার চেষ্টা করুন।',expiredOtp:'OTP-এর মেয়াদ শেষ হয়েছে। নতুন OTP নিন।',lockedOtp:'অনেকবার ভুল OTP দেওয়া হয়েছে। নতুন verification request নিন।',invalidPassword:'Password reset সম্পন্ন হয়নি। নতুন password policy যাচাই করুন।',forgotTitle:'পাসওয়ার্ড রিসেট',forgotDesc:'আপনার account-এর official email-এ OTP পাঠানো হবে।',newPassword:'নতুন পাসওয়ার্ড',resetPassword:'পাসওয়ার্ড আপডেট করুন',show:'পাসওয়ার্ড দেখান',hide:'পাসওয়ার্ড লুকান'
  }:{
    brandSub:'DIU RESEARCH COLLABORATION NETWORK',back:'Back to home',eyebrow:'A UNIVERSITY RESEARCH NETWORK',storyTitle:'Good research happens with the right people.',storyText:'Find students and faculty whose interests, skills and goals complement yours. Build a team and move meaningful work forward.',pointOne:'Discover researchers beyond your department',pointTwo:'Understand matches with clear explanations',pointThree:'Build a record of work and collaboration',storyFoot:'Email ownership · Privacy first · Manual affiliation review',loginEyebrow:'PICK UP WHERE YOU LEFT OFF',signupEyebrow:'BECOME PART OF THE NETWORK',loginTitle:'Welcome back',loginDesc:'Sign in with your ResearchConnect account. Your backend role determines which workspace opens.',signupTitle:'Create a student account',signupDesc:'Start by verifying your official DIU student email address.',fullName:'Full name',email:'DIU student email',emailHint:'Student email format: name###-##-####@diu.edu.bd. The server checks eligibility.',username:'Username',usernameHint:'3–30 characters; letters, numbers, dots, underscores and hyphens.',password:'Password',passwordHint:'At least 12 characters and at most 72 UTF-8 bytes.',confirm:'Confirm password',forgot:'Forgot password?',agree:'I agree to the Research Gate community guidelines and privacy notice.',requestOtp:'Send email OTP',verifyOtp:'Verify OTP',finishSignup:'Create account',sendOtpAgain:'Resend OTP',continueLogin:'Back to sign in',switchLogin:'Already have an account?',switchSignup:'New to Research Gate?',signupAction:'Sign in',loginAction:'Create a student account',submitLogin:'Sign in',demoTitle:'Faculty preview',demoFaculty:'Open faculty UI preview',demoNote:'This is a local preview with sample data, not a real faculty account. Admin access requires a backend-issued ADMIN account.',privacy:'You control your profile visibility and sharing preferences.',prototype:'Secure account access',passwords:'Your passwords do not match.',required:'Please complete all required fields.',emailError:'Enter a valid DIU student email address.',passwordError:'Password must be at least 12 characters and no more than 72 UTF-8 bytes.',usernameError:'Username must be 3–30 characters and use only allowed characters.',termsError:'Accept the community guidelines to continue.',nameError:'Enter your full name.',otpError:'Enter the 6-digit code from your email.',invalidOtp:'The OTP could not be verified. Check the code and try again.',expiredOtp:'This OTP has expired. Request a new code.',lockedOtp:'Too many incorrect attempts. Request a new verification code.',invalidPassword:'Password reset was rejected. Check the password policy and try again.',forgotTitle:'Reset your password',forgotDesc:'We will send a verification code to your account email address.',newPassword:'New password',resetPassword:'Update password',show:'Show password',hide:'Hide password'
  };
  useEffect(()=>{setStage(type==='signup'?'signup-email':type==='forgot'?'forgot-email':'login');setError('');setNotice('');},[type]);
  const run=async(action)=>{setBusy(true);setError('');setNotice('');try{await action();}catch(err){setError(err?.message||'The request could not be completed.');}finally{setBusy(false);}};
  const passwordValid=(value)=>Array.from(value||'').length>=12&&new TextEncoder().encode(value||'').length<=72;
  const validUsername=(value)=>/^[A-Za-z0-9._-]{3,30}$/.test(value);
  const requestSignupOtp=(event)=>{event.preventDefault();if(!displayName.trim()){setError(copy.nameError);return;}if(!email.trim()||!/^\S+@\S+\.\S+$/.test(email.trim())){setError(copy.emailError);return;}if(!signupAgreed){setError(copy.termsError);return;}run(async()=>{const result=await api.requestSignupOtp(email.trim());setChallengeId(result.challengeId);setStage('signup-verify');setNotice(isBn?'আপনার email-এ OTP পাঠানো হয়েছে।':'A verification code was sent to your email address.');});};
  const verifySignupOtp=(event)=>{event.preventDefault();if(!/^\d{6}$/.test(otp)){setError(copy.otpError);return;}run(async()=>{const result=await api.verifySignupOtp(challengeId,otp);if(result.outcome!=='VERIFIED'||!result.signupToken){const map={INVALID:copy.invalidOtp,EXPIRED:copy.expiredOtp,LOCKED:copy.lockedOtp,NOT_PENDING:copy.invalidOtp,ALREADY_VERIFIED:copy.invalidOtp};throw new Error(map[result.outcome]||copy.invalidOtp);}setSignupToken(result.signupToken);setStage('signup-complete');setNotice(isBn?'ইমেইল যাচাই হয়েছে। এখন username ও password তৈরি করুন।':'Email verified. Choose your username and password to finish signup.');});};
  const completeSignup=(event)=>{event.preventDefault();if(!validUsername(username)){setError(copy.usernameError);return;}if(!passwordValid(password)){setError(copy.passwordError);return;}if(password!==confirm){setError(copy.passwords);return;}run(async()=>{const created=await api.completeSignup(signupToken,username.trim(),password);setStage('login');setUsername(created?.username||username.trim());setPassword('');setConfirm('');setNotice(isBn?'অ্যাকাউন্ট তৈরি হয়েছে। লগইন করা হচ্ছে…':'Account created. Signing in…');const signedIn=await api.login(username.trim(),password);await onAuthenticated(signedIn,displayName.trim());});};
  const submitLogin=(event)=>{event.preventDefault();if(!username.trim()||!password){setError(copy.required);return;}run(async()=>{const result=await api.login(username.trim(),password);await onAuthenticated(result);});};
  const resendSignupOtp=()=>run(async()=>{const result=await api.requestSignupOtp(email.trim());setChallengeId(result.challengeId);setOtp('');setNotice(isBn?'নতুন OTP পাঠানো হয়েছে।':'A new OTP has been sent.');});
  const requestResetOtp=(event)=>{event.preventDefault();if(!/^\S+@\S+\.\S+$/.test(email.trim())){setError(copy.emailError);return;}run(async()=>{await api.requestPasswordResetOtp(email.trim());setStage('forgot-verify');setNotice(isBn?'যদি এই email-এ active account থাকে, OTP পাঠানো হয়েছে।':'If an active account exists for this email, a verification code has been sent.');});};
  const verifyResetOtp=(event)=>{event.preventDefault();if(!/^\d{6}$/.test(otp)){setError(copy.otpError);return;}run(async()=>{const result=await api.verifyPasswordResetOtp(email.trim(),otp);if(result.outcome!=='VERIFIED'||!result.passwordResetToken){const map={INVALID:copy.invalidOtp,EXPIRED:copy.expiredOtp,LOCKED:copy.lockedOtp,NOT_PENDING:copy.invalidOtp,ALREADY_VERIFIED:copy.invalidOtp};throw new Error(map[result.outcome]||copy.invalidOtp);}setPasswordResetToken(result.passwordResetToken);setStage('forgot-password');setNotice(isBn?'OTP যাচাই হয়েছে। নতুন password দিন।':'OTP verified. Set a new password.');});};
  const completeReset=(event)=>{event.preventDefault();if(!passwordValid(newPassword)){setError(copy.passwordError);return;}if(newPassword!==newPasswordConfirm){setError(copy.passwords);return;}run(async()=>{await api.completePasswordReset(passwordResetToken,newPassword);setPassword('');setNewPassword('');setNewPasswordConfirm('');setStage('login');setNotice(isBn?'Password আপডেট হয়েছে। নতুন password দিয়ে লগইন করুন।':'Password updated. Sign in with your new password.');});};
  const goHome=()=>{setAuthView(null);onDemoAccess('public');};
  const switchType=(next)=>{setError('');setNotice('');setAuthView(next);};
  const inputField=(label,name,value,setValue,options={})=><label className={`rg-auth-field rg-auth-field-${name}`} key={name}><span>{label}{options.required!==false&&<b>*</b>}</span><div className="rg-auth-input">{options.icon&&<Icon name={options.icon} size={18}/>}<input name={name} type={options.type||'text'} value={value} onChange={e=>setValue(e.target.value)} placeholder={options.placeholder||''} autoComplete={options.autoComplete||'off'} inputMode={options.inputMode} maxLength={options.maxLength} required={options.required!==false} minLength={options.minLength}/>{options.password&&<button type="button" className="rg-auth-password-toggle" onClick={()=>options.toggle(v=>!v)} aria-label={options.visible?copy.hide:copy.show}><Icon name={options.visible?'eye':'lock'} size={18}/></button>}</div>{options.hint&&<small>{options.hint}</small>}</label>;
  const passwordRules=(value,confirmation)=> <div className="rg-auth-password-rules" aria-live="polite">{[
    [Array.from(value||'').length>=12,isBn?'কমপক্ষে ১২ অক্ষর':'At least 12 characters'],
    [Boolean(value)&&new TextEncoder().encode(value||'').length<=72,isBn?'সর্বোচ্চ ৭২ UTF-8 bytes':'Within 72 UTF-8 bytes'],
    [Boolean(confirmation)&&value===confirmation,isBn?'পাসওয়ার্ড মিলেছে':'Passwords match']
  ].map(([valid,label])=><span className={valid?'is-valid':''} key={label}><Icon name={valid?'check-circle':'info'} size={13}/>{label}</span>)}</div>;
  return <div className="rg-auth-screen">
    <header className="rg-auth-topbar">
      <button className="rg-auth-brand" onClick={goHome} aria-label="Research Gate home"><span className="rg-auth-brand-mark"><Icon name="network" size={22}/></span><span><strong>Research Gate</strong><small>{copy.brandSub}</small></span></button>
      <div className="rg-auth-header-actions"><Badge tone="neutral" dot>{copy.prototype}</Badge><button className="rg-auth-tool" onClick={()=>setLang(lang==='en'?'bn':'en')}><Icon name="globe" size={16}/>{lang==='en'?'বাংলা':'English'}</button><button className="rg-auth-tool rg-auth-theme" onClick={event=>applyThemeWithRipple(theme==='light'?'dark':'light',setTheme,event)} aria-label="Toggle theme"><Icon name={theme==='light'?'moon':'sun'} size={17}/></button><NightLight className="rg-auth-tool" lang={lang}/><button className="rg-auth-back" onClick={goHome}>{copy.back}<Icon name="arrow-up-right" size={15}/></button></div>
    </header>
    <main className="rg-auth-shell">
      <aside className="rg-auth-story">
        <div className="rg-auth-story-top"><span className="rg-auth-kicker"><i/>{copy.eyebrow}</span><span className="rg-auth-network-mark"><Icon name="network" size={21}/></span></div>
        <div className="rg-auth-story-content"><div className="rg-auth-network-visual" aria-hidden="true"><div className="rg-auth-orbit rg-auth-orbit-one"/><div className="rg-auth-orbit rg-auth-orbit-two"/><div className="rg-auth-center"><Icon name="network" size={28}/></div><span className="rg-auth-node rg-auth-node-one"><Avatar initials="NR" color="sage" size="md"/></span><span className="rg-auth-node rg-auth-node-two"><Avatar initials="SK" color="rose" size="md"/></span><span className="rg-auth-node rg-auth-node-three"><Avatar initials="TJ" color="lilac" size="md"/></span><span className="rg-auth-node rg-auth-node-four"><Avatar initials="AH" color="sage" size="md"/></span></div><h1>{copy.storyTitle}</h1><p>{copy.storyText}</p><div className="rg-auth-benefits"><div><Icon name="check-circle" size={18}/><span>{copy.pointOne}</span></div><div><Icon name="sparkles" size={18}/><span>{copy.pointTwo}</span></div><div><Icon name="shield" size={18}/><span>{copy.pointThree}</span></div></div></div>
        <div className="rg-auth-story-footer"><Icon name="shield" size={16}/>{copy.storyFoot}</div>
      </aside>
      <section className="rg-auth-form-area"><div className={`rg-auth-card rg-auth-card-${stage}`}>
        <div className="rg-auth-card-head"><div><span className="rg-auth-card-eyebrow">{forgot?copy.forgotTitle:signup?copy.signupEyebrow:copy.loginEyebrow}</span><h2>{signup?copy.signupTitle:forgot?copy.forgotTitle:copy.loginTitle}</h2><p>{signup?copy.signupDesc:forgot?copy.forgotDesc:copy.loginDesc}</p></div><span className="rg-auth-card-icon"><Icon name={signup?'user-plus':forgot?'key-round':'lock'} size={23}/></span></div>
        {flowSteps.length>0&&<div className="rg-auth-stepper" aria-label={isBn?'প্রক্রিয়ার ধাপ':'Account setup progress'}>
          <div className="rg-auth-stepper-label"><span>{signup?(isBn?'অ্যাকাউন্ট তৈরি':'ACCOUNT SETUP'):(isBn?'পাসওয়ার্ড রিসেট':'PASSWORD RESET')}</span><b>{isBn?`ধাপ ${flowIndex+1} / ৩`:`STEP ${flowIndex+1} OF 3`}</b></div>
          <div className="rg-auth-stepper-items">{flowSteps.map((label,index)=><div key={label} className={`rg-auth-stepper-item ${index<flowIndex?'is-complete':''} ${index===flowIndex?'is-current':''}`}><i>{index<flowIndex?<Icon name="check" size={12}/>:index+1}</i><span>{label}</span></div>)}</div>
          <div className="rg-auth-stepper-track"><span style={{width:`${((flowIndex+1)/3)*100}%`}}/></div>
        </div>}
        {stage==='login'&&<div className="rg-auth-login-context"><span className="rg-auth-login-context-icon"><Icon name="graduation" size={19}/></span><span><b>{isBn?'ResearchConnect অ্যাক্সেস':'ResearchConnect access'}</b><small>{isBn?'Username ও password দিয়ে নিরাপদে প্রবেশ করুন':'Use your username and password to access your workspace'}</small></span><Badge tone="good"><Icon name="shield" size={11}/> DIU</Badge></div>}
        <div className="rg-auth-trust-row"><span><Icon name="shield" size={15}/> {isBn?'নিরাপদ session':'Secure session'}</span><span><Icon name="network" size={15}/> DIU network</span></div>
        {error&&<div className="rg-auth-error" role="alert"><Icon name="alert" size={17}/><span>{error}</span></div>}
        {notice&&<div className="rg-auth-success" role="status"><Icon name="check-circle" size={17}/><span>{notice}</span></div>}

        {stage==='login'&&<form className="rg-auth-form" onSubmit={submitLogin}>
          {inputField(copy.username,'username',username,setUsername,{icon:'user',placeholder:'your-username',autoComplete:'username',maxLength:30})}
          {inputField(copy.password,'password',password,setPassword,{icon:'lock',type:showPassword?'text':'password',placeholder:'Enter your password',autoComplete:'current-password',password:true,toggle:setShowPassword,visible:showPassword})}
          <div className="rg-auth-login-options"><span>{isBn?'Backend অনুমোদিত account':'Backend-authenticated accounts'}</span><button type="button" onClick={()=>{setError('');setNotice('');setStage('forgot-email');}}>{copy.forgot}</button></div>
          <Button arrow="right" type="submit" size="lg" className="rg-auth-submit" disabled={busy}>{busy?(isBn?'লগইন হচ্ছে…':'Signing in…'):copy.submitLogin}</Button>
          <div className="rg-auth-privacy"><Icon name="shield" size={16}/><span>{copy.privacy}</span></div>
        </form>}

        {stage==='signup-email'&&<form className="rg-auth-form" onSubmit={requestSignupOtp}>
          {inputField(copy.fullName,'displayName',displayName,setDisplayName,{icon:'user',placeholder:'e.g. Arif Hasan',autoComplete:'name',maxLength:120})}
          {inputField(copy.email,'email',email,setEmail,{icon:'mail',type:'email',placeholder:'tahmid241-15-256@diu.edu.bd',autoComplete:'email',maxLength:320,hint:copy.emailHint})}
          <label className="rg-auth-consent"><input id="rg-signup-agree" type="checkbox" checked={signupAgreed} onChange={e=>setSignupAgreed(e.target.checked)}/><span>{copy.agree}</span></label>
          <Button arrow="right" type="submit" size="lg" className="rg-auth-submit" disabled={busy}>{busy?'Sending…':copy.requestOtp}</Button>
        </form>}

        {stage==='signup-verify'&&<form className="rg-auth-form" onSubmit={verifySignupOtp}>
          <div className="rg-auth-step-note"><Icon name="mail-check" size={20}/><span>{isBn?`OTP পাঠানো হয়েছে: ${email}`:`Enter the 6-digit code sent to ${email}`}</span></div>
          {inputField(isBn?'৬ সংখ্যার OTP':'6-digit OTP','otp',otp,setOtp,{icon:'shield-check',placeholder:'000000',autoComplete:'one-time-code',inputMode:'numeric',maxLength:6})}
          <Button arrow="right" type="submit" size="lg" className="rg-auth-submit" disabled={busy||otp.length!==6}>{busy?'Verifying…':copy.verifyOtp}</Button>
          <button type="button" className="rg-auth-text-action" disabled={busy} onClick={resendSignupOtp}>{copy.sendOtpAgain}</button>
        </form>}

        {stage==='signup-complete'&&<form className="rg-auth-form" onSubmit={completeSignup}>
          <div className="rg-auth-step-note"><Icon name="check-circle" size={20}/><span>{isBn?'Student email সফলভাবে যাচাই হয়েছে।':'Student email verified. Complete your account credentials.'}</span></div>
          {inputField(copy.username,'username',username,setUsername,{icon:'user',placeholder:'researcher.username',autoComplete:'username',maxLength:30,hint:copy.usernameHint})}
          {inputField(copy.password,'password',password,setPassword,{icon:'lock',type:showPassword?'text':'password',placeholder:'Create a strong password',autoComplete:'new-password',minLength:12,password:true,toggle:setShowPassword,visible:showPassword,hint:copy.passwordHint})}
          {inputField(copy.confirm,'confirm',confirm,setConfirm,{icon:'lock',type:showConfirm?'text':'password',placeholder:'Repeat your password',autoComplete:'new-password',minLength:12,password:true,toggle:setShowConfirm,visible:showConfirm})}
          {passwordRules(password,confirm)}
          <Button arrow="right" type="submit" size="lg" className="rg-auth-submit" disabled={busy}>{busy?'Creating account…':copy.finishSignup}</Button>
        </form>}

        {stage==='forgot-email'&&<form className="rg-auth-form" onSubmit={requestResetOtp}>
          {inputField(copy.email,'email',email,setEmail,{icon:'mail',type:'email',placeholder:'your-student-email@diu.edu.bd',autoComplete:'email',maxLength:320})}
          <Button arrow="right" type="submit" size="lg" className="rg-auth-submit" disabled={busy}>{busy?'Sending…':copy.requestOtp}</Button>
        </form>}
        {stage==='forgot-verify'&&<form className="rg-auth-form" onSubmit={verifyResetOtp}>
          <div className="rg-auth-step-note"><Icon name="mail-check" size={20}/><span>{isBn?'যদি active account থাকে, email-এ OTP পাঠানো হয়েছে।':'If an active account exists, an OTP has been sent to the account email.'}</span></div>
          {inputField(copy.email,'email',email,setEmail,{icon:'mail',type:'email',placeholder:'your-student-email@diu.edu.bd',autoComplete:'email',maxLength:320})}
          {inputField(isBn?'৬ সংখ্যার OTP':'6-digit OTP','otp',otp,setOtp,{icon:'shield-check',placeholder:'000000',autoComplete:'one-time-code',inputMode:'numeric',maxLength:6})}
          <Button arrow="right" type="submit" size="lg" className="rg-auth-submit" disabled={busy||otp.length!==6}>{busy?'Verifying…':copy.verifyOtp}</Button>
        </form>}
        {stage==='forgot-password'&&<form className="rg-auth-form" onSubmit={completeReset}>
          {inputField(copy.newPassword,'newPassword',newPassword,setNewPassword,{icon:'lock',type:showPassword?'text':'password',placeholder:'Enter a new password',autoComplete:'new-password',minLength:12,password:true,toggle:setShowPassword,visible:showPassword,hint:copy.passwordHint})}
          {inputField(copy.confirm,'newPasswordConfirm',newPasswordConfirm,setNewPasswordConfirm,{icon:'lock',type:showConfirm?'text':'password',placeholder:'Repeat the new password',autoComplete:'new-password',minLength:12,password:true,toggle:setShowConfirm,visible:showConfirm})}
          {passwordRules(newPassword,newPasswordConfirm)}
          <Button arrow="right" type="submit" size="lg" className="rg-auth-submit" disabled={busy}>{busy?'Updating…':copy.resetPassword}</Button>
        </form>}

        {stage==='login'&&<>
          <div className="rg-auth-divider"><span>{isBn?'অথবা Faculty preview':'Or preview the faculty UI'}</span></div>
          <div className="rg-demo-workspaces"><div><b>{copy.demoTitle}</b><small>{copy.demoNote}</small></div><div className="rg-demo-buttons rg-demo-buttons-single"><Button variant="outline" onClick={()=>onDemoAccess('faculty')} icon="graduation">{copy.demoFaculty}</Button></div></div>
        </>}
        <div className="rg-auth-switch">
          {signup?<><span>{copy.switchLogin}</span><button onClick={()=>switchType('login')}>{copy.signupAction}<Icon name="arrow-right" size={15}/></button></>:forgot?<><span>{copy.continueLogin}</span><button onClick={()=>{setStage('login');setError('');setNotice('');}}>{copy.continueLogin}<Icon name="arrow-right" size={15}/></button></>:<><span>{copy.switchSignup}</span><button onClick={()=>switchType('signup')}>{copy.loginAction}<Icon name="arrow-right" size={15}/></button></>}
        </div>
      </div><div className="rg-auth-footnote"><span>© 2026 Research Gate · DIU</span><span>{signup?'Student email OTP verification':'Cookie session · CSRF protected'}</span></div></section>
    </main>
  </div>;
}

function GuideBot({role,lang,page,guideState,setGuideState,onNavigate,onDismiss}) {
  const isBn=lang==='bn';
  const steps=getGuideSteps(role,lang);
  const isOpen=guideState?.role===role;
  const index=isOpen?Math.min(guideState.index,steps.length-1):0;
  const phase=isOpen?(guideState.phase||'welcome'):'closed';
  const step=steps[index]||steps[0];
  const [pointer,setPointer]=useState(null);
  const [botView,setBotView]=useState('guide');
  const [helpQuery,setHelpQuery]=useState('');
  const [helpResult,setHelpResult]=useState(null);
  const [helpHistory,setHelpHistory]=useState([]);
  const roleLabel=role==='student'?(isBn?'শিক্ষার্থী গাইড':'Student guide'):role==='faculty'?(isBn?'শিক্ষক গাইড':'Faculty guide'):role==='admin'?(isBn?'অ্যাডমিন গাইড':'Admin guide'):(isBn?'প্ল্যাটফর্ম গাইড':'Platform guide');
  const helpItems=role==='admin' ? [
    {title:isBn?'Affiliation verification রিভিউ':'Review affiliations',page:'admin-verification',keywords:['verify','verification','affiliation','student','faculty','approve','reject','যাচাই','ভেরিফাই','অনুমোদন','শিক্ষার্থী','শিক্ষক'],en:'Open the live verification queue, view the protected ID-card document, record an approve/reject reason and inspect per-case audit history.',bn:'Live verification queue খুলুন, protected ID-card দেখুন, approve/reject reason লিখুন এবং প্রতিটি case-এর audit history পর্যালোচনা করুন।'},
    {title:isBn?'অডিট ইতিহাস দেখুন':'View affiliation audit history',page:'admin-audit',keywords:['audit','history','activity','log','decision','অডিট','ইতিহাস','কার্যক্রম'],en:'Select a verification case loaded from the backend queue to inspect its audit events. A global audit feed is not currently available.',bn:'Backend queue থেকে load হওয়া verification case বেছে তার audit event দেখুন। Global audit feed এখনো নেই।'}
  ] : role==='public' ? [
    {title:isBn?'গবেষক খুঁজুন':'Discover researchers',page:'discover',keywords:['researcher','people','collaborator','faculty','student','find','search','গবেষক','সহযোগী','খুঁজ','খুঁজব','মানুষ','শিক্ষক','শিক্ষার্থী'],en:'Browse researcher profiles and narrow the list by keyword, department and role. Open a profile to inspect interests and skills.',bn:'Keyword, department ও role দিয়ে researcher খুঁজুন। Profile খুলে interest ও skills দেখুন।'},
    {title:isBn?'গবেষণার সুযোগ দেখুন':'Explore opportunities',page:'opportunities',keywords:['opportunity','project','join','apply','recruit','সুযোগ','প্রজেক্ট','যোগ দিতে','আবেদন'],en:'Explore research opportunities, compare project requirements and sign in when you are ready to apply or create a listing.',bn:'Research opportunity দেখুন, project requirements তুলনা করুন, apply বা listing তৈরি করতে sign in করুন।'}
  ] : [
    {title:isBn?'সহযোগী খুঁজুন':'Find collaborators',page:'discover',keywords:['researcher','people','collaborator','faculty','student','find','search','গবেষক','সহযোগী','খুঁজ','খুঁজব','মানুষ','শিক্ষক','শিক্ষার্থী'],en:'Open Discover to search people by name, department, interests and skills. Save a profile or open it to review the available details.',bn:'নাম, department, interests ও skills দিয়ে মানুষ খুঁজতে Discover খুলুন। Profile save করুন অথবা details দেখুন।'},
    {title:isBn?'Smart Matches বুঝুন':'Explore smart matches',page:'matches',keywords:['match','matching','recommendation','fit','score','recommend','ম্যাচ','মিল','সুপারিশ','রিকমেন্ড'],en:'Smart Matches groups suggested researchers and opportunities. Open “Why this fit?” to inspect the sample matching signals and limitations.',bn:'Smart Matches-এ suggested researcher ও opportunity দেখুন। Sample signal ও limitation বুঝতে “Why this fit?” খুলুন।'},
    {title:isBn?'গবেষণার সুযোগ খুঁজুন':'Find an opportunity',page:'opportunities',keywords:['opportunity','project','apply','join','recruit','post','সুযোগ','প্রজেক্ট','আবেদন','যোগ দিন'],en:'Open Opportunities to search active listings. You can inspect the lead, skills needed, time commitment and deadline before applying.',bn:'Active listing খুঁজতে Opportunities খুলুন। Apply করার আগে lead, skills, সময় ও deadline দেখুন।'},
    {title:isBn?'প্রজেক্টের অগ্রগতি দেখুন':'Track project work',page:'projects',keywords:['project','task','milestone','deliverable','progress','team','প্রজেক্ট','কাজ','মাইলস্টোন','অগ্রগতি','টিম'],en:'Open My Projects to review project status, milestones, task progress and contribution records in the current workspace prototype.',bn:'Project status, milestone, task progress ও contribution record দেখতে My Projects খুলুন।'},
    {title:isBn?'আবেদন পর্যালোচনা করুন':'Review applications',page:'requests',keywords:['request','invite','invitation','accept','reject','application','রিকোয়েস্ট','অনুরোধ','আমন্ত্রণ','গ্রহণ','প্রত্যাখ্যান','আবেদন'],en:'Open Requests & applications to review applications received across your own Opportunities, or track applications you submitted.',bn:'নিজের Opportunity-তে পাওয়া application review করতে অথবা নিজের জমা দেওয়া application track করতে Requests & applications খুলুন।'},
    {title:isBn?'বার্তা দেখুন':'Open messages',page:'messages',keywords:['message','chat','conversation','reply','মেসেজ','বার্তা','চ্যাট','উত্তর'],en:'Open Messages to view the prototype conversations and keep project communication together.',bn:'Prototype conversation দেখতে Messages খুলুন এবং project communication এক জায়গায় রাখুন।'},
    {title:isBn?'গবেষক প্রোফাইল সম্পূর্ণ করুন':'Improve your researcher profile',page:role==='student'?'profile':'portfolio',keywords:['profile','skills','interest','goal','availability','bio','প্রোফাইল','দক্ষতা','আগ্রহ','লক্ষ্য','সময়','উপলভ্যতা'],en:'Your profile stores your research interests, working areas, skills, goals, methods, tools and weekly availability. Keep each section accurate and current.',bn:'আপনার profile-এ research interest, working area, skills, goals, methods, tools ও weekly availability থাকে। তথ্য সঠিক ও updated রাখুন।'},
    {title:isBn?'ফিডব্যাক ও পোর্টফোলিও দেখুন':'Review feedback and portfolio',page:'portfolio',keywords:['feedback','reputation','portfolio','contribution','publication','ফিডব্যাক','মতামত','পোর্টফোলিও','অবদান','প্রকাশনা'],en:'Use Reputation & Feedback for collaboration-related feedback and Research Portfolio to present projects and demonstrated contributions.',bn:'Collaboration feedback-এর জন্য Reputation & Feedback এবং project ও contribution দেখাতে Research Portfolio ব্যবহার করুন।'},
    {title:isBn?'নোটিফিকেশন ও পছন্দ':'Manage notifications and settings',page:'settings',keywords:['notification','settings','privacy','theme','language','preference','নোটিফিকেশন','সেটিংস','গোপনীয়তা','ভাষা','থিম'],en:'Open Settings to review your interface preferences, theme, language and available privacy controls. Notifications are listed separately in the sidebar.',bn:'Theme, language ও privacy control দেখতে Settings খুলুন। Notification sidebar-এ আলাদা আছে।'}
  ];
  const getFocusSelector=(pageId)=>({
    home:'.rc-hero',dashboard:'.welcome-actions',profile:'.rg-profile-card',discover:'.discovery-layout',matches:'.match-planner-card',opportunities:'.opp-toolbar',projects:'.projects-grid',requests:'.request-list',messages:'.messages-layout',feedback:'.feedback-list',portfolio:'.portfolio-cover',saved:'.saved-tabs',notifications:'.notification-list',settings:'.settings-layout',
    'admin-overview':'.rc-admin-backend-page','admin-verification':'.rc-admin-verification-list','admin-audit':'.rc-admin-audit-case','admin-collaboration-audit':'.rc-admin-collaboration-audit'
  }[pageId]||'.page-header');
  useEffect(()=>{
    if(!isOpen||phase==='welcome'||botView==='help') { setPointer(null); return undefined; }
    let target=null;
    let frame=0;
    let timer=0;
    let settleTimer=0;
    let didInitialScroll=false;
    const locate=()=>{
      if(phase==='navigate') {
        const selector=role==='public'?`.rc-nav-shell [data-guide-nav="${step.page}"]`:`.sidebar [data-guide-nav="${step.page}"]`;
        target=document.querySelector(selector);
        if(target&&!didInitialScroll) { target.scrollIntoView?.({block:'nearest',inline:'nearest',behavior:'smooth'}); didInitialScroll=true; }
      } else {
        const root=document.querySelector(`[data-guide-page="${step.page}"]`);
        target=root?.querySelector(getFocusSelector(step.page))||root?.querySelector('.page-header')||root?.firstElementChild||null;
        if(target&&!didInitialScroll) { target.scrollIntoView?.({block:'center',behavior:'smooth'}); didInitialScroll=true; }
      }
      if(!target) { setPointer(null); return; }
      if(phase==='explain') target.classList.add('rg-guide-focus-target');
      const rect=target.getBoundingClientRect();
      if(!rect.width||!rect.height) { setPointer(null); return; }
      const isNavigate=phase==='navigate';
      const left=isNavigate?Math.min(window.innerWidth-120,Math.max(8,rect.left+8)):Math.min(window.innerWidth-116,Math.max(8,rect.right-106));
      const top=isNavigate?Math.min(window.innerHeight-64,rect.bottom+2):Math.max(8,rect.top-43);
      const next={left,top,kind:isNavigate?'nav':'page',box:{left:rect.left-6,top:rect.top-6,width:rect.width+12,height:rect.height+12}};
      setPointer(prev=>JSON.stringify(prev)===JSON.stringify(next)?prev:next);
    };
    const follow=()=>{locate();frame=window.requestAnimationFrame(follow);};
    timer=window.setTimeout(follow,60);
    const onChange=()=>{locate();};
    window.addEventListener('resize',onChange);
    window.addEventListener('scroll',onChange,true);
    return ()=>{
      window.clearTimeout(timer);
      window.clearTimeout(settleTimer);
      if(frame)window.cancelAnimationFrame(frame);
      window.removeEventListener('resize',onChange);
      window.removeEventListener('scroll',onChange,true);
      target?.classList.remove('rg-guide-focus-target');
    };
  },[isOpen,phase,role,page,index,step?.page,botView]);

  const start=()=>{setBotView('guide');setGuideState({role,index:0,phase:'navigate',automatic:false});};
  const move=(direction)=>{
    if(direction>0) {
      if(phase==='welcome') { start(); return; }
      if(phase==='navigate') return;
      if(index>=steps.length-1) { onDismiss(role); return; }
      setGuideState({role,index:index+1,phase:'navigate',automatic:false});
      return;
    }
    if(phase==='welcome') return;
    if(index===0) { setGuideState({role,index:0,phase:'navigate',automatic:false}); return; }
    setGuideState({role,index:index-1,phase:'navigate',automatic:false});
  };
  const askGuide=(event)=>{
    event.preventDefault();
    const raw=helpQuery.trim();
    if(!raw) return;
    const q=raw.toLowerCase();
    const best=findHelp(raw,helpItems,page);
    const result=best||{title:isBn?'আমি কোন বিষয়ে সাহায্য করতে পারি?':'Here are a few things I can help with',page:null,en:'Try a task such as finding collaborators, reviewing requests, exploring opportunities or managing your profile. Choose one of the shortcuts below to open the right area.',bn:'সহযোগী খোঁজা, request দেখা, opportunity explore করা বা profile পরিচালনার মতো বিষয় লিখুন। নিচের shortcut দিয়ে সরাসরি প্রয়োজনীয় জায়গায় যেতে পারেন।'};
    setHelpResult(result);
    setHelpHistory(items=>[{question:raw,resultTitle:result.title},...items].slice(0,3));
  };
  const openHelpResult=()=>{if(!helpResult?.page)return;onNavigate(helpResult.page);setBotView('guide');setHelpQuery('');setHelpResult(null);};
  const panelTitle=phase==='welcome'?(isBn?'চলুন Research Gate ঘুরে দেখি':'Let’s explore Research Gate'):step.title;
  const panelDescription=phase==='welcome'
    ?(isBn?'আপনার role অনুযায়ী গুরুত্বপূর্ণ feature দেখাব। আপনি page খুলবেন, আমি প্রয়োজনীয় অংশ বুঝিয়ে দেব।':'Explore the features for your role. You open each page; I’ll explain the key areas and actions.')
    :phase==='navigate'
      ?(isBn?`“${step.title}” খুলতে sidebar-এর highlighted menu-তে click করুন।`:`Open “${step.title}” from the highlighted sidebar item.`)
      :(isBn?`${step.description} এই page-এর গুরুত্বপূর্ণ অংশটি highlight করা হয়েছে।`:`${step.description} The key area on this page is highlighted.`);
  const panelTip=phase==='welcome'
    ?(isBn?'Guided tour চালান, অথবা Ask Guide tab থেকে নির্দিষ্ট কোনো feature খুঁজুন।':'Start a guided tour, or use Ask Guide to find a feature or learn a workflow.')
    :step.tip;
  const progressCount=phase==='welcome'?0:index+1;
  const progressWidth=phase==='welcome'?0:((index+1)/steps.length)*100;
  const nextLabel=phase==='welcome'?(isBn?'গাইড শুরু করুন':'Start tour'):phase==='navigate'?(isBn?'মেনুতে click করুন':'Open highlighted page'):(index===steps.length-1?(isBn?'গাইড শেষ করুন':'Finish tour'):(isBn?'পরের পেজ':'Next page'));
  const quickHelpItems=role==='admin'?helpItems.slice(0,3):role==='public'?helpItems:([helpItems[0],helpItems.find(item=>item.page==='opportunities'),helpItems.find(item=>item.page===(role==='student'?'profile':'portfolio'))].filter(Boolean));

  return <div className={`rg-guide-root ${isOpen?'is-open':''}`}>
    {isOpen&&pointer&&<div className="rg-tour-ring" style={pointer.box} aria-hidden="true"/>}
    {isOpen&&pointer&&<div className={`rg-guide-pointer rg-guide-pointer-${pointer.kind}`} style={{left:`${pointer.left}px`,top:`${pointer.top}px`}} aria-hidden="true"><span>{pointer.kind==='nav'?'👆':'👇'}</span><small>{pointer.kind==='nav'?(isBn?'এখানে click করুন':'Open this page'):(isBn?'এই অংশটি দেখুন':'Look here')}</small></div>}
    {isOpen&&<section className="rg-guide-panel" role="dialog" aria-modal="false" aria-label={isBn?'Research Gate Guide Bot':'Research Gate Guide Bot'}>
      <div className="rg-guide-panel-head"><span className="rg-guide-avatar"><Icon name="sparkles" size={20}/><i/></span><div><small>RESEARCH GATE · GUIDE BOT</small><strong>{isBn?'আপনার workspace সহকারী':'Your workspace assistant'}</strong><span className="rg-guide-status"><i/>{isBn?'সাহায্যের জন্য প্রস্তুত':'Ready to help'}</span></div><button className="rg-guide-close" onClick={()=>onDismiss(role)} aria-label={isBn?'গাইড বন্ধ করুন':'Close guide'}><Icon name="x" size={17}/></button></div>
      <div className="rg-guide-tabs" role="tablist" aria-label={isBn?'সহায়তার ধরন':'Help mode'}>
        <button type="button" role="tab" aria-selected={botView==='guide'} className={botView==='guide'?'active':''} onClick={()=>setBotView('guide')}><Icon name="book" size={14}/>{isBn?'Guided tour':'Guided tour'}</button>
        <button type="button" role="tab" aria-selected={botView==='help'} className={botView==='help'?'active':''} onClick={()=>{setBotView('help');setPointer(null);}}><Icon name="message" size={14}/>{isBn?'Ask Guide':'Ask Guide'}</button>
      </div>
      {botView==='help' ? <div className="rg-guide-help-view">
        <div className="rg-guide-help-intro"><span className="rg-guide-step-icon"><Icon name="sparkles" size={22}/></span><div><b>{isBn?'কী করতে চান?':'What would you like to do?'}</b><p>{isBn?'একটি প্রশ্ন লিখুন অথবা shortcut বেছে নিন।':'Ask about a feature or choose a shortcut to open it.'}</p></div></div>
        <form className="rg-guide-ask-form" onSubmit={askGuide}><Icon name="search" size={16}/><input value={helpQuery} onChange={e=>setHelpQuery(e.target.value)} placeholder={isBn?'যেমন: collaborator কীভাবে খুঁজব?':'e.g. How do I find collaborators?'} aria-label={isBn?'Guide Bot-কে প্রশ্ন করুন':'Ask Guide Bot'}/><button type="submit" disabled={!helpQuery.trim()} aria-label={isBn?'জিজ্ঞাসা করুন':'Ask'}><Icon name="arrow-up-right" size={16}/></button></form>
        <div className="rg-guide-quick-label">{isBn?'QUICK ACTIONS':'QUICK ACTIONS'}</div>
        <div className="rg-guide-quick-actions">{quickHelpItems.map(item=><button key={item.title} type="button" onClick={()=>{setHelpQuery(item.title);setHelpResult(item);}}>{item.title}<Icon name="arrow-up-right" size={13}/></button>)}</div>
        {helpResult ? <article className="rg-guide-answer"><div className="rg-guide-answer-top"><span><Icon name="check-circle" size={15}/>{isBn?'প্রস্তাবিত সহায়তা':'SUGGESTED HELP'}</span><Badge tone="good">{helpResult.page? (isBn?'পাওয়া গেছে':'Available'):(isBn?'সহায়তা':'Help')}</Badge></div><h3>{helpResult.title}</h3><p>{isBn?helpResult.bn:helpResult.en}</p>{helpResult.page&&<button type="button" className="rg-guide-open-page" onClick={openHelpResult}>{isBn?'পেজটি খুলুন':'Open this page'}<Icon name="arrow-right" size={15}/></button>}</article> : <div className="rg-guide-help-empty"><Icon name="lightbulb" size={18}/><span>{isBn?'নির্দিষ্ট প্রশ্ন করলে আমি সংশ্লিষ্ট feature ও page দেখাব।':'Ask a specific question and I’ll point you to the right feature and page.'}</span></div>}
        {helpHistory.length>0&&<div className="rg-guide-recent"><span>{isBn?'সাম্প্রতিক প্রশ্ন':'RECENT'}</span>{helpHistory.map((h,i)=><button type="button" key={`${h.question}-${i}`} onClick={()=>{setHelpQuery(h.question);const match=helpItems.find(x=>x.title===h.resultTitle);setHelpResult(match||null);}}>{h.question}</button>)}</div>}
        <div className="rg-guide-help-note"><Icon name="info" size={14}/>{isBn?'এটি built-in product guide; account data বা AI backend-এ query পাঠায় না।':'Built-in product help. Questions stay in this interface; no backend or AI service is called.'}</div>
      </div> : <>
        <div className="rg-guide-progress"><span style={{width:`${progressWidth}%`}}/></div>
        <div className="rg-guide-content">
          <div className="rg-guide-meta"><Badge tone="neutral">{roleLabel}</Badge><span>{phase==='welcome'?(isBn?'শুরু করার আগে':'READY TO START'):(isBn?`ধাপ ${progressCount} / ${steps.length}`:`STEP ${String(progressCount).padStart(2,'0')} / ${steps.length}`)}</span></div>
          <div className="rg-guide-step-icon"><Icon name={phase==='welcome'?'sparkles':phase==='navigate'?'menu':'book'} size={23}/></div>
          <h3>{panelTitle}</h3><p>{panelDescription}</p>
          {phase!=='welcome'&&<div className="rg-guide-current-page"><span className="rg-guide-current-dot"/><span>{isBn?'বর্তমান ধাপ':'CURRENT STEP'}</span><b>{step.title}</b></div>}
          <div className="rg-guide-tip"><Icon name="lightbulb" size={16}/><span>{panelTip}</span></div>
          {phase==='welcome'&&<div className="rg-guide-role-summary"><span><Icon name="shield" size={15}/>{roleLabel}</span><span><Icon name="network" size={15}/>{steps.length} {isBn?'টি গাইডেড ধাপ':'guided steps'}</span></div>}
        </div>
        <div className="rg-guide-panel-foot">
          <button className="rg-guide-skip" onClick={()=>onDismiss(role)}>{isBn?'ট্যুর বন্ধ করুন':'Close tour'}</button>
          <div>
            {phase!=='welcome'&&<button className="rg-guide-prev" onClick={()=>move(-1)} aria-label={isBn?'আগের ধাপ':'Previous step'}><Icon name="arrow-left" size={16}/></button>}
            <button className="rg-guide-next" onClick={()=>move(1)} disabled={phase==='navigate'}>{nextLabel}<Icon name={phase==='welcome'?'arrow-right':phase==='navigate'?'arrow-right':index===steps.length-1?'check':'arrow-right'} size={16}/></button>
          </div>
        </div>
      </>}
    </section>}
    <div className="rg-guide-fab-wrap"><span className="rg-guide-fab-label">{isBn?'Guide Bot':'Guide Bot'}</span><button className="rg-guide-fab" onClick={()=>{if(isOpen)onDismiss(role);else{setBotView('help');setGuideState({role,index:0,phase:'welcome',automatic:false});}}} aria-label={isOpen?(isBn?'Guide Bot বন্ধ করুন':'Close Guide Bot'):(isBn?'Guide Bot খুলুন':'Open Guide Bot')} title={isBn?'Guide Bot খুলুন':'Open Guide Bot'}><span className="rg-guide-fab-ring"/><span className="rg-guide-fab-core"><Icon name={isOpen?'x':'sparkles'} size={23}/></span><i className="rg-guide-fab-spark rg-guide-fab-spark-one"/><i className="rg-guide-fab-spark rg-guide-fab-spark-two"/></button></div>
  </div>;
}

function Modal({modal,setModal,t,lang='en',mode,onConnect,onApply,appliedIds,savedIds,toggleSaved,createOpportunity,createProject,submitFeedback,notify}) { useEffect(()=>{if(!modal)return;const old=document.body.style.overflow;document.body.style.overflow='hidden';const esc=e=>{if(e.key==='Escape')setModal(null);};window.addEventListener('keydown',esc);return()=>{document.body.style.overflow=old;window.removeEventListener('keydown',esc);};},[modal,setModal]); if(!modal)return null; const close=()=>setModal(null); const title=modal.type==='researcher-detail'?modal.data?.name:modal.type==='opportunity-detail'?modal.data?.title:modal.type==='create-opportunity'?t('createOpportunityTitle'):modal.type==='create-project'?t('createProject'):modal.type==='feedback'?`Feedback · ${modal.data?.person||'Collaborator'}`:modal.type==='edit-profile'?'Edit researcher profile':'Prototype information'; return <div className="modal-backdrop" role="presentation" onMouseDown={e=>{if(e.target===e.currentTarget)close();}}><section className={`modal-card ${modal.type==='researcher-detail'||modal.type==='opportunity-detail'?'modal-detail':''}`} role="dialog" aria-modal="true" aria-labelledby="modal-title"><header className="modal-header"><div><div className="eyebrow">RESEARCH GATE</div><h2 id="modal-title">{title}</h2></div><button className="icon-button" aria-label={t('close')} onClick={close}><Icon name="x"/></button></header>{modal.type==='researcher-detail'&&<ResearcherDetail data={modal.data} t={t} lang={lang} mode={mode} onConnect={onConnect} saved={savedIds.includes(modal.data.id)} toggleSaved={toggleSaved} close={close} notify={notify}/>}{modal.type==='opportunity-detail'&&<OpportunityDetail data={modal.data} t={t} lang={lang} mode={mode} onApply={onApply} applied={appliedIds.includes(modal.data.id)} saved={savedIds.includes(modal.data.id)} toggleSaved={toggleSaved} close={close}/>}{modal.type==='create-opportunity'&&<form className="modal-form" onSubmit={createOpportunity}><div className="modal-intro">Be specific about the research goal, the skills needed and the time commitment. Student-led projects are welcome.</div><label className="form-field"><span>{t('title')} *</span><input name="title" required minLength="5" placeholder="e.g. Bangla research paper search assistant"/></label><div className="form-two-col"><label className="form-field"><span>{t('topic')} *</span><input name="topic" required placeholder="e.g. NLP, Medical AI"/></label><label className="form-field"><span>{t('openings')}</span><select name="openings" defaultValue="1"><option value="1">1 researcher</option><option value="2">2 researchers</option><option value="3">3 researchers</option><option value="4">4+ researchers</option></select></label></div><label className="form-field"><span>{t('description')} *</span><textarea name="description" required rows="4" placeholder="What problem will the team work on? What would a contribution look like?"/></label><label className="form-field"><span>{t('requiredSkills')}</span><input name="skills" placeholder="Python, Research design, Statistics"/><small>Separate skills with commas.</small></label><div className="form-two-col"><label className="form-field"><span>{t('commitment')}</span><select name="commitment"><option>3–5 hrs / week</option><option>4–6 hrs / week</option><option>6–8 hrs / week</option><option>8+ hrs / week</option></select></label><label className="form-field"><span>{t('duration')}</span><select name="duration"><option>6 weeks</option><option>8 weeks</option><option>10 weeks</option><option>12 weeks</option><option>1 semester</option></select></label></div><label className="form-field"><span>{t('deadline')}</span><input name="deadline" type="text" placeholder="e.g. Dec 15, 2026"/></label><div className="form-guidance"><Icon name="shield" size={15}/> Do not include private participant data or confidential dataset links in a public opportunity.</div><div className="modal-actions"><Button variant="outline" onClick={close}>{t('cancel')}</Button><Button type="submit" icon="plus">{t('publish')}</Button></div></form>}{modal.type==='create-project'&&<form className="modal-form" onSubmit={createProject}><div className="modal-intro">Start with a clear goal. You can add collaborators, responsibilities and milestones after the project is created.</div><label className="form-field"><span>{t('projectTitle')} *</span><input name="title" required placeholder="Name this research project"/></label><label className="form-field"><span>{t('topic')}</span><input name="topic" placeholder="Research area"/></label><label className="form-field"><span>{t('projectGoal')}</span><textarea name="description" rows="4" placeholder="What question will your team explore?"/></label><div className="form-guidance"><Icon name="users" size={15}/> Student-led projects are supported. Faculty involvement depends on research and university policy.</div><div className="modal-actions"><Button variant="outline" onClick={close}>{t('cancel')}</Button><Button type="submit" icon="plus">Create project</Button></div></form>}{modal.type==='feedback'&&<form className="modal-form" onSubmit={submitFeedback}><div className="feedback-modal-context"><Avatar initials={modal.data?.initials||'RC'} color={modal.data?.color||'sage'}/><span><b>{modal.data?.project||'Research collaboration'}</b><small>{modal.data?.role||'Collaborator'} · Verified project participants only</small></span></div><div className="form-guidance"><Icon name="shield" size={15}/> Your detailed feedback is private by default. Focus on observed work and agreed responsibilities—not personal traits.</div>{(modal.data?.criteria||['Communication','Reliability','Teamwork','Contribution']).map((c,i)=><RatingInput key={c} label={c} name={`rating-${i}`}/>) }<label className="form-field"><span>What went well?</span><textarea name="strengths" rows="2" placeholder="Mention specific, constructive examples…"/></label><label className="form-field"><span>What could improve?</span><textarea name="improvements" rows="2" placeholder="Offer actionable suggestions, not personal criticism…"/></label><label className="auth-agree"><input type="checkbox" name="confirm" required/><span>I confirm this feedback is based on a real collaboration and does not disclose confidential information.</span></label><div className="modal-actions"><Button variant="outline" onClick={close}>{t('cancel')}</Button><Button arrow="right" type="submit">Submit private feedback</Button></div></form>}{modal.type==='edit-profile'&&<form className="modal-form" onSubmit={e=>{e.preventDefault();close();notify('Profile edits saved locally for this demo.');}}><label className="form-field"><span>{t('fullName')}</span><input defaultValue={mode==='faculty'?'Nadia Rahman':'Arif Hasan'}/></label><label className="form-field"><span>Research goals</span><textarea rows="3" defaultValue="Find collaborators for practical, reproducible research."/></label><label className="form-field"><span>Skills</span><input defaultValue="Python, FastAPI, Research methods"/></label><label className="form-field"><span>Weekly availability</span><select defaultValue="4–6 hrs / week"><option>2–3 hrs / week</option><option>4–6 hrs / week</option><option>6–8 hrs / week</option><option>8+ hrs / week</option></select></label><div className="modal-actions"><Button variant="outline" onClick={close}>{t('cancel')}</Button><Button icon="check" type="submit">{t('saveChanges')}</Button></div></form>}{modal.type==='prototype-info'&&<div className="modal-form"><p>ResearchConnect is connected to the Spring Boot backend for the account, researcher-profile and affiliation workflows listed below. Other collaboration areas remain clearly labelled as frontend prototypes until the corresponding backend APIs are implemented.</p><div className="prototype-capabilities">{[['Authentication & account','Student email OTP signup, role-based login (Student / Faculty / Admin), logout, CSRF-protected sessions and email-OTP password reset'],['Researcher profile','Create/update researcher profile, manage weekly availability and save server-side profile visibility'],['Affiliation verification','View affiliation records, edit academic details, upload private JPEG/PNG ID-card evidence and resubmit rejected documents within backend limits'],['Researcher discovery','Search the authenticated directory by keyword, focus category and focus name with backend pagination'],['Admin verification','Live pending queue, private no-store document preview, reasoned approve/reject decisions and per-case audit history'],['Notifications','Major collaboration and affiliation decisions use transactional email plus the in-app inbox; routine project changes and new messages use in-app notifications.'],['Research Project Workspace','Private project creation and listing, project details and updates, lifecycle transitions, optimistic version checks, and milestone management use protected backend APIs'],['Not yet backed by APIs','Smart matching, feedback, portfolio records, reports/appeals and taxonomy management']].map(([a,b],index)=><div key={a}><Icon name={index===7?'info':'check-circle'} size={17}/><span><b>{a}</b><small>{b}</small></span></div>)}</div><div className="modal-actions"><Button icon="check" onClick={close}>Got it</Button></div></div>}</section></div>; }
function ResearcherDetail({data,t,lang='en',mode='student',onConnect,saved,toggleSaved,close,notify}) { const match=getMockResearcherMatch(data,mode); return <div className="detail-content"><div className="detail-person-head"><Avatar initials={data.initials} color={data.color} size="2xl" verified={data.verified}/><div><h3>{data.name}</h3><p>{data.title} · {data.department}</p><div className="detail-badges">{data.verified&&<Badge tone="good"><Icon name="check-circle" size={12}/> Affiliation verified</Badge>}{data.tags.map(t=><Badge key={t}>{t}</Badge>)}</div></div></div><p className="detail-bio">{data.bio}</p><div className="detail-stat-strip"><div><b><AnimatedNumber value={data.collaborations}/></b><span>Collaborations</span></div><div><b>{data.experience}</b><span>Experience</span></div><div><b><AnimatedNumber value={data.rating==='—'?'—':data.rating}/></b><span>Feedback summary</span><small><AnimatedNumber value={data.ratingCount}/> reviews</small></div></div><div className="detail-section"><h3><Icon name="network" size={17}/> Research interests</h3><div className="topic-pills">{data.interests.map(x=><span key={x}>{x}</span>)}</div></div><div className="detail-section"><h3><Icon name="check-square" size={17}/> Skills</h3><div className="skill-line">{data.skills.map(x=><span key={x}>{x}</span>)}</div></div><div className="detail-section detail-availability"><Icon name="clock" size={18}/><div><b>Availability</b><span>{data.availability}</span></div></div><div className="detail-reason"><Icon name="sparkles" size={17}/><div><b>Why this profile may be relevant</b><p>Its listed interests and skills overlap with active research areas in the university network. Confirm fit and availability directly before making a project commitment.</p></div></div><div className="detail-match-summary"><div><span>Suggested research fit</span><strong><AnimatedNumber value={match.score} suffix="%"/></strong></div><MatchBreakdown match={match} t={t} lang={lang}/></div><div className="modal-actions detail-actions"><Button variant="outline" onClick={()=>toggleSaved(data.id)} icon="bookmark">{saved?'Remove saved':'Save profile'}</Button><Button onClick={()=>{onConnect(data);close();}} icon="send">Send collaboration request</Button></div><div className="detail-private-note"><Icon name="shield" size={14}/> Contact information is only shared through approved connections.</div></div>; }
function OpportunityDetail({data,t,lang='en',mode='student',onApply,applied,saved,toggleSaved,close}) { const match=getMockOpportunityMatch(data,mode); return <div className="detail-content"><div className="opportunity-detail-labels"><Badge tone={data.role==='Faculty-led'?'blue':'lilac'}>{data.role}</Badge><Badge tone={data.verified?'good':'warning'} dot>{data.verified?'Verified lead':'Verification pending'}</Badge><Badge>{data.status}</Badge></div><p className="detail-bio">{data.description}</p><div className="detail-stat-strip"><div><b><AnimatedNumber value={data.openings}/></b><span>Open roles</span></div><div><b>{data.commitment}</b><span>Commitment</span></div><div><b>{data.duration}</b><span>Duration</span></div></div><div className="detail-section"><h3><Icon name="users" size={17}/> Project lead</h3><p>{data.creator} · {data.department}</p><small>Lead affiliation verification and project scope should be checked before sharing sensitive information.</small></div><div className="detail-section"><h3><Icon name="network" size={17}/> Research area</h3><div className="topic-pills"><span>{data.topic}</span><span>{data.department}</span><span>{data.stage}</span></div></div><div className="detail-section"><h3><Icon name="check-square" size={17}/> Skills needed</h3><div className="skill-line">{data.skills.map(s=><span key={s}>{s}</span>)}</div></div><div className="opportunity-fit-detail"><div><span>Suggested research fit</span><b><AnimatedNumber value={match.score} suffix="%"/></b></div><div className="fit-track"><AnimatedProgress value={match.score}/></div><small>Recommendation only; final selection should consider project requirements and the applicant’s own goals.</small><MatchBreakdown match={match} t={t} lang={lang}/></div><div className="detail-deadline"><Icon name="calendar" size={17}/><span><b>Application deadline</b><small>{data.deadline} · {data.applicants} current applicants</small></span></div><div className="modal-actions detail-actions"><Button variant="outline" icon="bookmark" onClick={()=>toggleSaved(data.id)}>{saved?'Remove saved':'Save opportunity'}</Button><Button onClick={()=>{onApply(data);close();}} disabled={applied} icon={applied?'check':undefined} arrow={applied?undefined:'right'}>{applied?'Application submitted':'Apply to join'}</Button></div></div>; }
function RatingInput({label,name}) { const [value,setValue]=useState('');return <fieldset className="rating-input"><legend>{label}</legend><div className="rating-options">{[1,2,3,4,5].map(n=><label key={n} className={value===String(n)?'chosen':''}><input type="radio" name={name} value={n} checked={value===String(n)} onChange={e=>setValue(e.target.value)} required/><span>{n}</span></label>)}</div><small>1 = Needs improvement · 5 = Consistently strong</small></fieldset>; }
function Toast({message}) { if(!message)return null;return <div className="toast" role="status"><span className="toast-check"><Icon name="check" size={15}/></span>{message}<span className="toast-progress"/></div>; }
