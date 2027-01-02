package com.researchconnect.service.impl;

import com.researchconnect.dto.*;
import com.researchconnect.entity.*;
import com.researchconnect.enums.*;
import com.researchconnect.repository.*;
import com.researchconnect.service.CollaborationEmailNotificationService;
import com.researchconnect.service.ResearchProjectCollaborationService;
import org.springframework.data.domain.*;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import java.time.Clock;
import java.time.ZoneId;
import java.time.Instant;
import java.time.LocalDate;
import java.util.*;

@Service
public class ResearchProjectCollaborationServiceImpl implements ResearchProjectCollaborationService {
    private static final int MAX_PAGE_SIZE=50;
    private static final int HISTORY_SIZE=100;
    private final ResearchProjectRepository projectRepository;
    private final ResearchProjectMemberRepository memberRepository;
    private final ResearchProjectMilestoneRepository milestoneRepository;
    private final ResearchProjectResponsibilityRepository responsibilityRepository;
    private final ResearchProjectResponsibilityEventRepository responsibilityEventRepository;
    private final ResearchProjectTaskRepository taskRepository;
    private final ResearchProjectTaskEventRepository taskEventRepository;
    private final ResearchProjectTaskSubmissionRepository taskSubmissionRepository;
    private final ResearcherProfileRepository researcherProfileRepository;
    private final JdbcTemplate jdbcTemplate;
    private final ResearchProjectContributionRepository contributionRepository;
    private final ResearchProjectContributionEventRepository contributionEventRepository;
    private final ResearchProjectWorkingAgreementRepository agreementRepository;
    private final ResearchProjectWorkingAgreementAcknowledgementRepository acknowledgementRepository;
    private final ResearchProjectAgreementAcknowledgementEventRepository acknowledgementEventRepository;
    private final UserRepository userRepository;
    private final UserRoleRepository userRoleRepository;
    private final CollaborationEmailNotificationService emailService;
    private final Clock clock;

    private static final ZoneId BUSINESS_DATE_ZONE = ZoneId.of("Asia/Dhaka");

    private LocalDate businessToday() {
        return LocalDate.now(clock.withZone(BUSINESS_DATE_ZONE));
    }

    public ResearchProjectCollaborationServiceImpl(ResearchProjectRepository projectRepository,
            ResearchProjectMemberRepository memberRepository, ResearchProjectMilestoneRepository milestoneRepository,
            ResearchProjectResponsibilityRepository responsibilityRepository,
            ResearchProjectResponsibilityEventRepository responsibilityEventRepository,
            ResearchProjectTaskRepository taskRepository, ResearchProjectTaskEventRepository taskEventRepository,
            ResearchProjectTaskSubmissionRepository taskSubmissionRepository, ResearcherProfileRepository researcherProfileRepository, JdbcTemplate jdbcTemplate,
            ResearchProjectContributionRepository contributionRepository,
            ResearchProjectContributionEventRepository contributionEventRepository,
            ResearchProjectWorkingAgreementRepository agreementRepository,
            ResearchProjectWorkingAgreementAcknowledgementRepository acknowledgementRepository,
            ResearchProjectAgreementAcknowledgementEventRepository acknowledgementEventRepository,
            UserRepository userRepository, UserRoleRepository userRoleRepository,
            CollaborationEmailNotificationService emailService, Clock clock) {
        this.projectRepository=projectRepository; this.memberRepository=memberRepository;
        this.milestoneRepository=milestoneRepository; this.responsibilityRepository=responsibilityRepository;
        this.responsibilityEventRepository=responsibilityEventRepository; this.taskRepository=taskRepository;
        this.taskEventRepository=taskEventRepository; this.taskSubmissionRepository=taskSubmissionRepository;
        this.researcherProfileRepository=researcherProfileRepository; this.jdbcTemplate=jdbcTemplate; this.contributionRepository=contributionRepository;
        this.contributionEventRepository=contributionEventRepository; this.agreementRepository=agreementRepository;
        this.acknowledgementRepository=acknowledgementRepository; this.acknowledgementEventRepository=acknowledgementEventRepository;
        this.userRepository=userRepository; this.userRoleRepository=userRoleRepository;
        this.emailService=emailService; this.clock=clock;
    }

    // -------------------- Responsibility assignment --------------------
    @Override @Transactional
    public ProjectResponsibilityResponse createResponsibility(UUID actorId,UUID projectId,ProjectResponsibilityCreateRequest r){
        ResearchProject p=ownedWritableProject(actorId,projectId); User assignee=eligibleAssignee(p,r.assigneeUserId());
        validateDates(r.startDate(),r.dueDate());
        ResearchProjectResponsibility x=new ResearchProjectResponsibility(); x.setProject(p);x.setCreatedBy(p.getOwner());x.setAssignee(assignee);
        x.setTitle(text(r.title(),3,180,"Responsibility title"));x.setDescription(optional(r.description(),3000,"Responsibility description"));
        x.setCategory(r.category());x.setStartDate(r.startDate());x.setDueDate(r.dueDate());x.setStatus(ProjectResponsibilityStatus.ASSIGNED);
        x=responsibilityRepository.saveAndFlush(x); logResponsibility(x,p.getOwner(),ProjectResponsibilityEventType.CREATED,null,x.getStatus(),null,assignee,null);
        emailService.queueProjectUpdate(CollaborationEmailEventType.PROJECT_RESPONSIBILITY_ASSIGNED,assignee,p.getOwner(),p,"RESPONSIBILITY",x.getId(),x.getTitle(),"ASSIGNED",null);
        return responsibility(x);
    }

    @Override @Transactional(readOnly=true)
    public ProjectResponsibilityPageResponse listResponsibilities(UUID actorId,UUID projectId,ProjectResponsibilityStatus status,UUID assigneeId,int page,int size){
        readableProject(actorId,projectId);Page<ResearchProjectResponsibility> result=responsibilityRepository.findProjectResponsibilities(projectId,status,assigneeId,pageable(page,size));
        return new ProjectResponsibilityPageResponse(result.getContent().stream().map(this::responsibility).toList(),result.getNumber(),result.getSize(),result.getTotalElements(),result.getTotalPages(),result.isFirst(),result.isLast());
    }
    @Override @Transactional(readOnly=true)
    public ProjectResponsibilityResponse getResponsibility(UUID actorId,UUID projectId,UUID id){readableProject(actorId,projectId);return responsibility(responsibility(id,projectId));}
    @Override @Transactional
    public ProjectResponsibilityResponse updateResponsibility(UUID actorId,UUID projectId,UUID id,ProjectResponsibilityUpdateRequest r){
        ResearchProject p=ownedWritableProject(actorId,projectId);ResearchProjectResponsibility x=responsibility(id,projectId);checkVersion(x.getVersion(),r.expectedVersion());
        if(x.getStatus()==ProjectResponsibilityStatus.COMPLETED||x.getStatus()==ProjectResponsibilityStatus.CANCELLED)throw conflict("A completed or cancelled responsibility cannot be edited.");
        validateDates(r.startDate(),r.dueDate());x.setTitle(text(r.title(),3,180,"Responsibility title"));x.setDescription(optional(r.description(),3000,"Responsibility description"));x.setCategory(r.category());x.setStartDate(r.startDate());x.setDueDate(r.dueDate());
        logResponsibility(x,p.getOwner(),ProjectResponsibilityEventType.UPDATED,x.getStatus(),x.getStatus(),x.getAssignee(),x.getAssignee(),null);
        emailService.queueProjectUpdate(CollaborationEmailEventType.PROJECT_RESPONSIBILITY_UPDATED,x.getAssignee(),p.getOwner(),p,"RESPONSIBILITY",x.getId(),x.getTitle(),"UPDATED",null);
        responsibilityRepository.saveAndFlush(x);return responsibility(x);
    }
    @Override @Transactional
    public ProjectResponsibilityResponse reassignResponsibility(UUID actorId,UUID projectId,UUID id,ProjectResponsibilityAssigneeRequest r){
        ResearchProject p=ownedWritableProject(actorId,projectId);ResearchProjectResponsibility x=responsibility(id,projectId);checkVersion(x.getVersion(),r.expectedVersion());
        if(x.getStatus()==ProjectResponsibilityStatus.COMPLETED||x.getStatus()==ProjectResponsibilityStatus.CANCELLED)throw conflict("A completed or cancelled responsibility cannot be reassigned.");
        User old=x.getAssignee();User next=eligibleAssignee(p,r.assigneeUserId());if(old.getId().equals(next.getId()))throw bad("The selected researcher is already assigned.");
        ProjectResponsibilityStatus from=x.getStatus();x.setAssignee(next);x.setStatus(ProjectResponsibilityStatus.ASSIGNED);x.setAcceptedAt(null);x.setCompletedAt(null);
        logResponsibility(x,p.getOwner(),ProjectResponsibilityEventType.REASSIGNED,from,x.getStatus(),old,next,"Responsibility reassigned by Project owner.");
        emailService.queueProjectUpdate(CollaborationEmailEventType.PROJECT_RESPONSIBILITY_REASSIGNED,old,p.getOwner(),p,"RESPONSIBILITY",x.getId(),x.getTitle(),"REASSIGNED",null);
        emailService.queueProjectUpdate(CollaborationEmailEventType.PROJECT_RESPONSIBILITY_REASSIGNED,next,p.getOwner(),p,"RESPONSIBILITY",x.getId(),x.getTitle(),"ASSIGNED",null);
        responsibilityRepository.saveAndFlush(x);return responsibility(x);
    }
    @Override @Transactional
    public ProjectResponsibilityResponse decideResponsibility(UUID actorId,UUID projectId,UUID id,ProjectResponsibilityDecisionRequest r){
        ResearchProject p=ownedOrMemberWritableProject(actorId,projectId);ResearchProjectResponsibility x=responsibility(id,projectId);
        if(!x.getAssignee().getId().equals(actorId))throw denied("Only the assigned researcher can decide this responsibility.");
        requireActiveActor(actorId);if(x.getStatus()!=ProjectResponsibilityStatus.ASSIGNED)throw conflict("Only an assigned responsibility can be accepted or declined.");
        if(r.decision()!=ProjectResponsibilityStatus.ACCEPTED&&r.decision()!=ProjectResponsibilityStatus.DECLINED)throw bad("Decision must be ACCEPTED or DECLINED.");
        ProjectResponsibilityStatus from=x.getStatus();x.setStatus(r.decision());if(r.decision()==ProjectResponsibilityStatus.ACCEPTED)x.setAcceptedAt(clock.instant());
        logResponsibility(x, user(actorId),r.decision()==ProjectResponsibilityStatus.ACCEPTED?ProjectResponsibilityEventType.ACCEPTED:ProjectResponsibilityEventType.DECLINED,from,x.getStatus(),x.getAssignee(),x.getAssignee(),safeDetail(r.comment(),1000));
        emailService.queueProjectUpdate(CollaborationEmailEventType.PROJECT_RESPONSIBILITY_DECIDED,p.getOwner(),user(actorId),p,"RESPONSIBILITY",x.getId(),x.getTitle(),r.decision().name(),null);responsibilityRepository.saveAndFlush(x);return responsibility(x);
    }
    @Override @Transactional
    public ProjectResponsibilityResponse updateResponsibilityStatus(UUID actorId,UUID projectId,UUID id,ProjectResponsibilityStatusRequest r){
        ResearchProject p=ownedOrMemberWritableProject(actorId,projectId);ResearchProjectResponsibility x=responsibility(id,projectId);User actor=user(actorId);
        if(!p.getOwner().getId().equals(actorId)&&!x.getAssignee().getId().equals(actorId))throw denied("Only the Project owner or assigned researcher can update this responsibility.");
        checkVersion(x.getVersion(),r.expectedVersion());if(r.status()!=ProjectResponsibilityStatus.IN_PROGRESS&&r.status()!=ProjectResponsibilityStatus.COMPLETED)throw bad("Use the decision endpoint for ACCEPTED or DECLINED; status updates support IN_PROGRESS or COMPLETED.");
        ProjectResponsibilityStatus from=x.getStatus();if(from!=ProjectResponsibilityStatus.ACCEPTED&&from!=ProjectResponsibilityStatus.IN_PROGRESS)throw conflict("The responsibility must be accepted before progress can be updated.");
        if(r.status()==ProjectResponsibilityStatus.COMPLETED&&taskRepository.existsByResponsibility_IdAndStatusIn(
                x.getId(),List.of(ProjectTaskStatus.TODO,ProjectTaskStatus.IN_PROGRESS,ProjectTaskStatus.BLOCKED,ProjectTaskStatus.IN_REVIEW,ProjectTaskStatus.CHANGES_REQUESTED)))
            throw conflict("Complete or cancel all open Tasks before completing this Responsibility.");
        x.setStatus(r.status());if(r.status()==ProjectResponsibilityStatus.COMPLETED)x.setCompletedAt(clock.instant());
        logResponsibility(x,actor,ProjectResponsibilityEventType.STATUS_CHANGED,from,x.getStatus(),x.getAssignee(),x.getAssignee(),safeDetail(r.comment(),1000));
        emailService.queueProjectUpdate(CollaborationEmailEventType.PROJECT_RESPONSIBILITY_STATUS_CHANGED,p.getOwner().getId().equals(actorId)?x.getAssignee():p.getOwner(),actor,p,"RESPONSIBILITY",x.getId(),x.getTitle(),r.status().name(),null);responsibilityRepository.saveAndFlush(x);return responsibility(x);
    }
    @Override @Transactional
    public ProjectResponsibilityResponse cancelResponsibility(UUID actorId,UUID projectId,UUID id){ResearchProject p=ownedWritableProject(actorId,projectId);ResearchProjectResponsibility x=responsibility(id,projectId);if(x.getStatus()==ProjectResponsibilityStatus.COMPLETED||x.getStatus()==ProjectResponsibilityStatus.CANCELLED)throw conflict("Responsibility is already terminal.");ProjectResponsibilityStatus from=x.getStatus();x.setStatus(ProjectResponsibilityStatus.CANCELLED);x.setCancelledAt(clock.instant());logResponsibility(x,p.getOwner(),ProjectResponsibilityEventType.CANCELLED,from,x.getStatus(),x.getAssignee(),x.getAssignee(),null);emailService.queueProjectUpdate(CollaborationEmailEventType.PROJECT_RESPONSIBILITY_CANCELLED,x.getAssignee(),p.getOwner(),p,"RESPONSIBILITY",x.getId(),x.getTitle(),"CANCELLED",null);for(ResearchProjectTask child:taskRepository.findAllByResponsibility_IdAndStatusIn(x.getId(),List.of(ProjectTaskStatus.TODO,ProjectTaskStatus.IN_PROGRESS,ProjectTaskStatus.BLOCKED,ProjectTaskStatus.IN_REVIEW,ProjectTaskStatus.CHANGES_REQUESTED))){ProjectTaskStatus taskFrom=child.getStatus();cancelPendingTaskSubmission(child,p.getOwner(),"The parent Responsibility was cancelled before this submission was reviewed.");child.setStatus(ProjectTaskStatus.CANCELLED);child.setCancelledAt(clock.instant());logTask(child,p.getOwner(),ProjectTaskEventType.CANCELLED,taskFrom,child.getStatus(),child.getAssignee(),child.getAssignee(),"Automatically cancelled because the parent Responsibility was cancelled.");emailService.queueProjectUpdate(CollaborationEmailEventType.PROJECT_TASK_CANCELLED,child.getAssignee(),p.getOwner(),p,"TASK",child.getId(),child.getTitle(),"CANCELLED",null);taskRepository.saveAndFlush(child);}responsibilityRepository.saveAndFlush(x);return responsibility(x);}
    @Override @Transactional(readOnly=true)
    public List<ProjectResponsibilityEventResponse> responsibilityHistory(UUID actorId,UUID projectId,UUID id){readableProject(actorId,projectId);responsibility(id,projectId);return responsibilityEventRepository.findAllByResponsibility_IdOrderByCreatedAtDescIdDesc(id,PageRequest.of(0,HISTORY_SIZE)).getContent().stream().map(e->new ProjectResponsibilityEventResponse(e.getId(),e.getEventType(),e.getActor().getId(),e.getActor().getUsername(),e.getFromStatus(),e.getToStatus(),id(e.getPreviousAssignee()),id(e.getNewAssignee()),e.getDetail(),e.getCreatedAt())).toList();}

    // -------------------- Task assignment and tracking --------------------
    @Override @Transactional
    public ProjectTaskResponse createTask(UUID actorId,UUID projectId,ProjectTaskCreateRequest r){
        ResearchProject p=ownedWritableProject(actorId,projectId);User assignee=eligibleAssignee(p,r.assigneeUserId());validateDates(r.startDate(),r.dueDate());
        ResearchProjectResponsibility responsibility=null;if(r.responsibilityId()!=null){responsibility=responsibility(r.responsibilityId(),projectId);if(responsibility.getStatus()!=ProjectResponsibilityStatus.ACCEPTED&&responsibility.getStatus()!=ProjectResponsibilityStatus.IN_PROGRESS)throw conflict("A Task can only be added after its parent Responsibility has been accepted and before it is completed or cancelled.");}
        ResearchProjectMilestone milestone=null;if(r.milestoneId()!=null){milestone=milestoneRepository.findById(r.milestoneId()).orElseThrow(()->notFound("Project milestone not found."));if(!milestone.getProject().getId().equals(projectId))throw bad("Milestone must belong to the same Project.");if(milestone.getStatus()==ProjectMilestoneStatus.COMPLETED||milestone.getStatus()==ProjectMilestoneStatus.CANCELLED)throw conflict("Tasks cannot be added to a completed or cancelled milestone.");}
        ResearchProjectTask t=new ResearchProjectTask();t.setProject(p);t.setResponsibility(responsibility);t.setMilestone(milestone);t.setAssignee(assignee);t.setCreatedBy(p.getOwner());t.setTitle(text(r.title(),3,180,"Task title"));t.setDescription(optional(r.description(),4000,"Task description"));t.setRequirements(optional(r.requirements(),10000,"Task requirements"));t.setDeliverables(optional(r.deliverables(),5000,"Task deliverables"));t.setProgressPercentage(0);t.setPriority(r.priority());t.setStatus(ProjectTaskStatus.TODO);t.setStartDate(r.startDate());t.setDueDate(r.dueDate());t=taskRepository.saveAndFlush(t);
        logTask(t,p.getOwner(),ProjectTaskEventType.CREATED,null,t.getStatus(),null,assignee,null);emailService.queueProjectUpdate(CollaborationEmailEventType.PROJECT_TASK_ASSIGNED,assignee,p.getOwner(),p,"TASK",t.getId(),t.getTitle(),"TODO",null);return task(t);
    }
    @Override @Transactional(readOnly=true)
    public ProjectTaskPageResponse listTasks(UUID actorId,UUID projectId,ProjectTaskStatus status,ProjectTaskPriority priority,UUID assigneeId,UUID responsibilityId,UUID milestoneId,int page,int size){readableProject(actorId,projectId);Page<ResearchProjectTask> result=taskRepository.findProjectTasks(projectId,status,priority,assigneeId,responsibilityId,milestoneId,pageable(page,size));return new ProjectTaskPageResponse(result.getContent().stream().map(this::task).toList(),result.getNumber(),result.getSize(),result.getTotalElements(),result.getTotalPages(),result.isFirst(),result.isLast());}
    @Override @Transactional(readOnly=true) public ProjectTaskResponse getTask(UUID actorId,UUID projectId,UUID id){readableProject(actorId,projectId);return task(task(id,projectId));}
    @Override @Transactional public ProjectTaskResponse updateTask(UUID actorId,UUID projectId,UUID id,ProjectTaskUpdateRequest r){ResearchProject p=ownedWritableProject(actorId,projectId);ResearchProjectTask t=taskRepository.findByIdAndProject_IdForUpdate(id,projectId).orElseThrow(()->notFound("Project task not found."));checkVersion(t.getVersion(),r.expectedVersion());if(terminal(t.getStatus()))throw conflict("A completed or cancelled task cannot be edited.");if(t.getStatus()==ProjectTaskStatus.IN_REVIEW)throw conflict("Task details are locked while a submission is awaiting review.");validateDates(r.startDate(),r.dueDate());t.setTitle(text(r.title(),3,180,"Task title"));t.setDescription(optional(r.description(),4000,"Task description"));if(r.requirements()!=null)t.setRequirements(optional(r.requirements(),10000,"Task requirements"));if(r.deliverables()!=null)t.setDeliverables(optional(r.deliverables(),5000,"Task deliverables"));t.setPriority(r.priority());t.setStartDate(r.startDate());t.setDueDate(r.dueDate());logTask(t,p.getOwner(),ProjectTaskEventType.UPDATED,t.getStatus(),t.getStatus(),t.getAssignee(),t.getAssignee(),null);emailService.queueProjectUpdate(CollaborationEmailEventType.PROJECT_TASK_UPDATED,t.getAssignee(),p.getOwner(),p,"TASK",t.getId(),t.getTitle(),"UPDATED",null);taskRepository.saveAndFlush(t);return task(t);}
    @Override @Transactional public ProjectTaskResponse reassignTask(UUID actorId,UUID projectId,UUID id,ProjectTaskAssigneeRequest r){ResearchProject p=ownedWritableProject(actorId,projectId);ResearchProjectTask t=taskRepository.findByIdAndProject_IdForUpdate(id,projectId).orElseThrow(()->notFound("Project task not found."));checkVersion(t.getVersion(),r.expectedVersion());if(terminal(t.getStatus()))throw conflict("A completed or cancelled task cannot be reassigned.");if(t.getStatus()==ProjectTaskStatus.IN_REVIEW)throw conflict("Task assignment is locked while a submission is awaiting review.");User old=t.getAssignee(),next=eligibleAssignee(p,r.assigneeUserId());if(old.getId().equals(next.getId()))throw bad("The selected researcher is already assigned.");t.setAssignee(next);logTask(t,p.getOwner(),ProjectTaskEventType.REASSIGNED,t.getStatus(),t.getStatus(),old,next,null);emailService.queueProjectUpdate(CollaborationEmailEventType.PROJECT_TASK_REASSIGNED,old,p.getOwner(),p,"TASK",t.getId(),t.getTitle(),"REASSIGNED",null);emailService.queueProjectUpdate(CollaborationEmailEventType.PROJECT_TASK_REASSIGNED,next,p.getOwner(),p,"TASK",t.getId(),t.getTitle(),t.getStatus().name(),null);taskRepository.saveAndFlush(t);return task(t);}
    @Override @Transactional public ProjectTaskResponse updateTaskStatus(UUID actorId,UUID projectId,UUID id,ProjectTaskStatusRequest r){
        ResearchProject p=ownedOrMemberWritableProject(actorId,projectId);ResearchProjectTask t=taskRepository.findByIdAndProject_IdForUpdate(id,projectId).orElseThrow(()->notFound("Project task not found."));User actor=user(actorId);boolean owner=p.getOwner().getId().equals(actorId);if(!owner&&!t.getAssignee().getId().equals(actorId))throw denied("Only the Project owner or assigned researcher can update this Task.");checkVersion(t.getVersion(),r.expectedVersion());if(terminal(t.getStatus()))throw conflict("A completed or cancelled task cannot be changed.");ProjectTaskStatus from=t.getStatus(),to=r.status();
        if(to==ProjectTaskStatus.CANCELLED&&!owner)throw denied("Only the Project owner can cancel a Task.");
        if(to==ProjectTaskStatus.COMPLETED)throw conflict("Tasks must be submitted for review and approved before completion.");
        if(to==ProjectTaskStatus.IN_REVIEW||to==ProjectTaskStatus.CHANGES_REQUESTED)throw bad("Task review states are controlled by the submission workflow.");
        if(from==ProjectTaskStatus.IN_REVIEW&&to!=ProjectTaskStatus.CANCELLED)throw conflict("This Task is awaiting review. A reviewer must decide before work can continue.");
        if(to==ProjectTaskStatus.BLOCKED){String reason=text(r.blockedReason(),3,1000,"Blocked reason");t.setBlockedReason(reason);}
        else {t.setBlockedReason(null);}
        if(to==ProjectTaskStatus.CANCELLED){t.setCancelledAt(clock.instant()); cancelPendingTaskSubmission(t, actor, "The Task was cancelled before this submission was reviewed.");}
        else if(to==ProjectTaskStatus.IN_PROGRESS){if(from!=ProjectTaskStatus.TODO&&from!=ProjectTaskStatus.BLOCKED&&from!=ProjectTaskStatus.IN_PROGRESS&&from!=ProjectTaskStatus.CHANGES_REQUESTED)throw conflict("Invalid transition to IN_PROGRESS.");}
        else if(to==ProjectTaskStatus.TODO){if(!owner)throw denied("Only the Project owner can move a Task back to TODO.");if(from!=ProjectTaskStatus.IN_PROGRESS&&from!=ProjectTaskStatus.BLOCKED&&from!=ProjectTaskStatus.CHANGES_REQUESTED)throw conflict("Only an open Task can return to TODO.");t.setProgressPercentage(0);}
        else if(to!=ProjectTaskStatus.BLOCKED)throw bad("Unsupported task status.");
        t.setStatus(to);logTask(t,actor,to==ProjectTaskStatus.CANCELLED?ProjectTaskEventType.CANCELLED:ProjectTaskEventType.STATUS_CHANGED,from,to,t.getAssignee(),t.getAssignee(),safeDetail(r.blockedReason(),1000));
        User recipient=owner?t.getAssignee():p.getOwner();CollaborationEmailEventType event=to==ProjectTaskStatus.CANCELLED?CollaborationEmailEventType.PROJECT_TASK_CANCELLED:CollaborationEmailEventType.PROJECT_TASK_STATUS_CHANGED;emailService.queueProjectUpdate(event,recipient,actor,p,"TASK",t.getId(),t.getTitle(),to.name(),null);taskRepository.saveAndFlush(t);return task(t);
    }
    @Override @Transactional(readOnly=true) public List<ProjectTaskEventResponse> taskHistory(UUID actorId,UUID projectId,UUID id){readableProject(actorId,projectId);task(id,projectId);return taskEventRepository.findAllByTask_IdOrderByCreatedAtDescIdDesc(id,PageRequest.of(0,HISTORY_SIZE)).getContent().stream().map(e->new ProjectTaskEventResponse(e.getId(),e.getEventType(),e.getActor().getId(),e.getActor().getUsername(),e.getFromStatus(),e.getToStatus(),id(e.getPreviousAssignee()),id(e.getNewAssignee()),e.getDetail(),e.getCreatedAt())).toList();}
    @Override @Transactional
    public ProjectTaskSubmissionResponse submitTaskProgress(UUID actorId, UUID projectId, UUID taskId, ProjectTaskSubmissionCreateRequest request) {
        ResearchProject project=ownedOrMemberWritableProject(actorId,projectId);
        User actor=user(actorId); ResearchProjectTask task=taskRepository.findByIdAndProject_IdForUpdate(taskId,projectId).orElseThrow(()->notFound("Project task not found."));
        if(!task.getAssignee().getId().equals(actorId)) throw denied("Only the assigned researcher can submit progress for this Task.");
        if(terminal(task.getStatus())) throw conflict("A completed or cancelled Task cannot accept a new submission.");
        if(task.getStatus()==ProjectTaskStatus.IN_REVIEW) throw conflict("This Task already has a submission awaiting review.");
        if(request.progressPercentage()<task.getProgressPercentage()) throw bad("Progress cannot be lower than the previously recorded percentage.");
        String summary=text(request.updateSummary(),10,5000,"Progress update");
        String evidence=optional(request.evidenceReference(),1000,"Evidence reference");
        Map<UUID, User> reviewers = new LinkedHashMap<>();
        if (!project.getOwner().getId().equals(actorId)) reviewers.put(project.getOwner().getId(), project.getOwner());
        for (ResearchProjectMember member : memberRepository.findActiveMembersByProjectId(projectId)) {
            TaskReviewRole role = member.getTaskReviewRole();
            User memberUser = member.getMember();
            if (memberUser.getId().equals(actorId)) continue;
            if (role == TaskReviewRole.MENTOR || role == TaskReviewRole.SUPERVISOR) reviewers.put(memberUser.getId(), memberUser);
        }
        if (reviewers.isEmpty()) throw conflict("No eligible reviewer is available. The Project owner must designate an active Mentor/Supervisor before this owner-assigned Task can be submitted.");
        if (request.progressPercentage() < 0 || request.progressPercentage() > 100) throw bad("Progress must be between 0 and 100.");
        ProjectTaskStatus from=task.getStatus();
        task.setProgressPercentage(request.progressPercentage()); task.setStatus(ProjectTaskStatus.IN_REVIEW); task.setBlockedReason(null);
        task=taskRepository.saveAndFlush(task);
        ResearchProjectTaskSubmission submission=new ResearchProjectTaskSubmission();
        submission.setTask(task); submission.setProject(project); submission.setSubmittedBy(actor);
        submission.setProgressPercentage(request.progressPercentage()); submission.setUpdateSummary(summary);
        submission.setEvidenceReference(evidence); submission.setReviewStatus(ProjectTaskSubmissionStatus.PENDING); submission.setSubmittedAt(clock.instant());
        submission=taskSubmissionRepository.saveAndFlush(submission);
        logTask(task,actor,ProjectTaskEventType.SUBMITTED_FOR_REVIEW,from,ProjectTaskStatus.IN_REVIEW,task.getAssignee(),task.getAssignee(),"Progress submitted: "+request.progressPercentage()+"%.");
        for (User reviewer : reviewers.values()) {
            emailService.queueProjectUpdate(CollaborationEmailEventType.PROJECT_TASK_STATUS_CHANGED, reviewer, actor, project,
                    "TASK", task.getId(), task.getTitle(), ProjectTaskStatus.IN_REVIEW.name(), null);
        }
        return taskSubmission(submission);
    }

    @Override @Transactional(readOnly=true)
    public List<ProjectTaskSubmissionResponse> taskSubmissions(UUID actorId, UUID projectId, UUID taskId) {
        readableProject(actorId,projectId); task(taskId,projectId);
        return taskSubmissionRepository.findByTask_IdAndProject_IdOrderBySubmittedAtDescIdDesc(taskId,projectId,PageRequest.of(0,HISTORY_SIZE))
                .stream().map(this::taskSubmission).toList();
    }

    @Override @Transactional
    public ProjectTaskSubmissionResponse reviewTaskSubmission(UUID actorId, UUID projectId, UUID taskId, UUID submissionId, ProjectTaskReviewRequest request) {
        ResearchProject project=memberOrOwnerWritableProject(actorId,projectId);
        User reviewer=user(actorId); ResearchProjectTask task=taskRepository.findByIdAndProject_IdForUpdate(taskId,projectId).orElseThrow(()->notFound("Project task not found."));
        if(task.getAssignee().getId().equals(actorId)) throw denied("The assigned researcher cannot review their own Task submission.");
        if(!isTaskReviewer(project,actorId)) throw denied("Only the Project owner or an explicitly designated active Mentor/Supervisor can review Tasks.");
        ResearchProjectTaskSubmission submission=taskSubmissionRepository.findForUpdate(submissionId,taskId,projectId)
                .orElseThrow(()->notFound("Task submission not found."));
        ResearchProjectTaskSubmission latest=taskSubmissionRepository.findTopByTask_IdOrderBySubmittedAtDescIdDesc(taskId)
                .orElseThrow(()->notFound("Task submission not found."));
        if(!latest.getId().equals(submissionId)) throw conflict("Only the latest Task submission can be reviewed.");
        if(submission.getReviewStatus()!=ProjectTaskSubmissionStatus.PENDING || task.getStatus()!=ProjectTaskStatus.IN_REVIEW) throw conflict("This submission has already been reviewed or is no longer awaiting review.");
        String comment=optional(request.comment(),3000,"Review comment");
        if(request.decision()==ProjectTaskReviewDecision.REQUEST_CHANGES && (comment==null||comment.length()<3)) throw bad("A review comment of at least 3 characters is required when requesting changes.");
        if (request.decision() == null) throw bad("A review decision is required.");
        ProjectTaskStatus from=task.getStatus();
        submission.setReviewedBy(reviewer); submission.setReviewedAt(clock.instant()); submission.setReviewComment(comment);
        if (request.decision() == ProjectTaskReviewDecision.ACKNOWLEDGE_PROGRESS) {
            if (submission.getProgressPercentage() >= 100) throw conflict("A 100% submission must be approved or returned for changes, not acknowledged as partial progress.");
            submission.setReviewStatus(ProjectTaskSubmissionStatus.ACKNOWLEDGED);
            task.setStatus(ProjectTaskStatus.IN_PROGRESS);
            task.setCompletedAt(null); task.setCancelledAt(null); task.setBlockedReason(null);
            logTask(task,reviewer,ProjectTaskEventType.PROGRESS_UPDATED,from,ProjectTaskStatus.IN_PROGRESS,task.getAssignee(),task.getAssignee(),safeDetail(comment,1000));
        } else if(request.decision()==ProjectTaskReviewDecision.APPROVE) {
            if(submission.getProgressPercentage()<100) throw conflict("A Task can only be approved when the submitted progress is 100%. Acknowledge partial progress or request changes.");
            submission.setReviewStatus(ProjectTaskSubmissionStatus.APPROVED); task.setStatus(ProjectTaskStatus.COMPLETED);
            task.setProgressPercentage(100); task.setCompletedAt(clock.instant()); task.setCancelledAt(null); task.setBlockedReason(null);
            logTask(task,reviewer,ProjectTaskEventType.REVIEW_APPROVED,from,ProjectTaskStatus.COMPLETED,task.getAssignee(),task.getAssignee(),safeDetail(comment,1000));
        } else {
            submission.setReviewStatus(ProjectTaskSubmissionStatus.CHANGES_REQUESTED); task.setStatus(ProjectTaskStatus.CHANGES_REQUESTED);
            task.setCompletedAt(null); task.setCancelledAt(null); task.setProgressPercentage(submission.getProgressPercentage());
            logTask(task,reviewer,ProjectTaskEventType.CHANGES_REQUESTED,from,ProjectTaskStatus.CHANGES_REQUESTED,task.getAssignee(),task.getAssignee(),safeDetail(comment,1000));
        }
        taskRepository.saveAndFlush(task); submission=taskSubmissionRepository.saveAndFlush(submission);
        emailService.queueProjectUpdate(CollaborationEmailEventType.PROJECT_TASK_STATUS_CHANGED,task.getAssignee(),reviewer,project,"TASK",task.getId(),task.getTitle(),task.getStatus().name(),null);
        return taskSubmission(submission);
    }

    @Override @Transactional
    public void updateProjectMemberTaskReviewRole(UUID actorId, UUID projectId, UUID memberId, TaskReviewRole role) {
        ownedWritableProject(actorId,projectId);
        if(role==null) throw bad("A task review role is required.");
        ResearchProjectMember member=memberRepository.findActiveMemberForTaskReviewRoleForUpdate(memberId,projectId)
                .orElseThrow(()->notFound("Active Project member not found."));
        TaskReviewRole previous=member.getTaskReviewRole();
        if(previous==role) return;
        member.setTaskReviewRole(role); memberRepository.saveAndFlush(member);
        jdbcTemplate.update("INSERT INTO research_project_member_task_review_role_events (project_id,membership_id,member_user_id,actor_user_id,previous_role,new_role,created_at) VALUES (?,?,?,?,?,?,?)",
                projectId,member.getId(),member.getMember().getId(),actorId,previous.name(),role.name(),java.sql.Timestamp.from(clock.instant()));
    }

    private boolean isTaskReviewer(ResearchProject project, UUID actorId) {
        if(project.getOwner().getId().equals(actorId)) return true;
        return memberRepository.findActiveMembershipForUpdate(project.getId(),actorId)
                .map(member->member.getTaskReviewRole()==TaskReviewRole.MENTOR || member.getTaskReviewRole()==TaskReviewRole.SUPERVISOR)
                .orElse(false);
    }

    private void cancelPendingTaskSubmission(ResearchProjectTask task, User actor, String reason) {
        taskSubmissionRepository.findTopByTask_IdOrderBySubmittedAtDescIdDesc(task.getId()).ifPresent(submission -> {
            if (submission.getReviewStatus() != ProjectTaskSubmissionStatus.PENDING) return;
            submission.setReviewStatus(ProjectTaskSubmissionStatus.CANCELLED);
            submission.setReviewedBy(actor);
            submission.setReviewedAt(clock.instant());
            submission.setReviewComment(reason);
            taskSubmissionRepository.saveAndFlush(submission);
        });
    }

    private ProjectTaskSubmissionResponse taskSubmission(ResearchProjectTaskSubmission submission) {
        ResearcherProfile submitterProfile=researcherProfileRepository.findById(submission.getSubmittedBy().getId()).orElse(null);
        User reviewer=submission.getReviewedBy();
        ResearcherProfile reviewerProfile=reviewer==null?null:researcherProfileRepository.findById(reviewer.getId()).orElse(null);
        return new ProjectTaskSubmissionResponse(submission.getId(),submission.getTask().getId(),submission.getSubmittedBy().getId(),
                submission.getSubmittedBy().getUsername(),submitterProfile==null?null:submitterProfile.getDisplayName(),submitterProfile==null?null:submitterProfile.getAvatarUrl(),
                submission.getProgressPercentage(),submission.getUpdateSummary(),submission.getEvidenceReference(),submission.getReviewStatus(),
                reviewer==null?null:reviewer.getId(),reviewer==null?null:reviewer.getUsername(),reviewerProfile==null?null:reviewerProfile.getDisplayName(),reviewerProfile==null?null:reviewerProfile.getAvatarUrl(),
                submission.getReviewComment(),submission.getSubmittedAt(),submission.getReviewedAt());
    }

    // -------------------- Contribution ledger --------------------
    @Override @Transactional public ProjectContributionResponse createContribution(UUID actorId,UUID projectId,ProjectContributionCreateRequest r){
        ResearchProject p=memberOrOwnerWritableProject(actorId,projectId);if(r.contributionDate().isAfter(businessToday()))throw bad("Contribution date cannot be in the future.");ResearchProjectContribution c=new ResearchProjectContribution();c.setProject(p);c.setContributor(user(actorId));c.setCategory(r.category());c.setTitle(text(r.title(),3,180,"Contribution title"));c.setDescription(text(r.description(),10,5000,"Contribution description"));c.setContributionDate(r.contributionDate());c.setEvidenceReference(optional(r.evidenceReference(),500,"Evidence reference"));
        if(r.taskId()!=null){ResearchProjectTask t=task(r.taskId(),projectId);c.setRelatedTask(t);}if(r.responsibilityId()!=null)c.setRelatedResponsibility(responsibility(r.responsibilityId(),projectId));if(r.milestoneId()!=null){ResearchProjectMilestone m=milestoneRepository.findById(r.milestoneId()).orElseThrow(()->notFound("Milestone not found."));if(!m.getProject().getId().equals(projectId))throw bad("Milestone must belong to the same Project.");c.setRelatedMilestone(m);}
        c.setStatus(ProjectContributionStatus.SUBMITTED);c=contributionRepository.saveAndFlush(c);logContribution(c,user(actorId),ProjectContributionEventType.SUBMITTED,null,c.getStatus(),null);emailService.queueProjectUpdate(CollaborationEmailEventType.PROJECT_CONTRIBUTION_SUBMITTED,p.getOwner(),user(actorId),p,"CONTRIBUTION",c.getId(),c.getTitle(),"SUBMITTED",null);return contribution(c);
    }
    @Override @Transactional(readOnly=true) public List<ProjectContributionContributorSummaryResponse> contributionSummary(UUID actorId,UUID projectId){
        readableProject(actorId,projectId);
        return contributionRepository.summarizeByProjectId(projectId).stream().map(row -> new ProjectContributionContributorSummaryResponse(
                (UUID)row[0],(String)row[1],((Number)row[2]).longValue(),((Number)row[3]).longValue(),
                ((Number)row[4]).longValue(),((Number)row[5]).longValue(),((Number)row[6]).longValue()
        )).toList();
    }

    @Override @Transactional(readOnly=true) public ProjectContributionPageResponse listContributions(UUID actorId,UUID projectId,ProjectContributionStatus status,ProjectContributionCategory category,UUID contributorId,int page,int size){readableProject(actorId,projectId);Page<ResearchProjectContribution> result=contributionRepository.findProjectContributions(projectId,status,category,contributorId,pageable(page,size));return new ProjectContributionPageResponse(result.getContent().stream().map(this::contribution).toList(),result.getNumber(),result.getSize(),result.getTotalElements(),result.getTotalPages(),result.isFirst(),result.isLast());}
    @Override @Transactional(readOnly=true) public ProjectContributionResponse getContribution(UUID actorId,UUID projectId,UUID id){readableProject(actorId,projectId);return contribution(contribution(id,projectId));}
    @Override @Transactional public ProjectContributionResponse updateContribution(UUID actorId,UUID projectId,UUID id,ProjectContributionUpdateRequest r){ResearchProject p=memberOrOwnerWritableProject(actorId,projectId);ResearchProjectContribution c=contribution(id,projectId);if(!c.getContributor().getId().equals(actorId))throw denied("Only the contributor can edit their own record.");checkVersion(c.getVersion(),r.expectedVersion());if(c.getStatus()!=ProjectContributionStatus.SUBMITTED)throw conflict("Only a submitted contribution can be edited before review or dispute.");c.setCategory(r.category());c.setTitle(text(r.title(),3,180,"Contribution title"));c.setDescription(text(r.description(),10,5000,"Contribution description"));if(r.contributionDate().isAfter(businessToday()))throw bad("Contribution date cannot be in the future.");c.setContributionDate(r.contributionDate());c.setEvidenceReference(optional(r.evidenceReference(),500,"Evidence reference"));logContribution(c,user(actorId),ProjectContributionEventType.UPDATED,c.getStatus(),c.getStatus(),null);contributionRepository.saveAndFlush(c);emailService.queueProjectUpdate(CollaborationEmailEventType.PROJECT_CONTRIBUTION_UPDATED,p.getOwner(),user(actorId),p,"CONTRIBUTION",c.getId(),c.getTitle(),"UPDATED",null);return contribution(c);}
    @Override @Transactional public ProjectContributionResponse reviewContribution(UUID actorId,UUID projectId,UUID id,ProjectContributionReviewRequest r){
        ResearchProject p=ownedOrMemberWritableProject(actorId,projectId);ResearchProjectContribution c=contribution(id,projectId);User reviewer=user(actorId);boolean owner=p.getOwner().getId().equals(actorId);boolean memberReviewer=!owner&&isActiveMember(projectId,actorId);
        if(owner){if(c.getContributor().getId().equals(actorId))throw denied("The Project owner cannot review their own contribution.");}
        else if(!memberReviewer||!c.getContributor().getId().equals(p.getOwner().getId()))throw denied("A team member may review only a contribution submitted by the Project owner.");
        checkVersion(c.getVersion(),r.expectedVersion());if(c.getStatus()!=ProjectContributionStatus.SUBMITTED&&c.getStatus()!=ProjectContributionStatus.DISPUTED)throw conflict("Only submitted or disputed contributions can be reviewed.");if(r.status()!=ProjectContributionStatus.ACKNOWLEDGED&&r.status()!=ProjectContributionStatus.REJECTED)throw bad("Review status must be ACKNOWLEDGED or REJECTED.");if(r.status()==ProjectContributionStatus.REJECTED&&(r.reviewComment()==null||r.reviewComment().isBlank()))throw bad("A reason is required when rejecting a contribution.");
        ProjectContributionStatus from=c.getStatus();c.setStatus(r.status());c.setReviewedBy(reviewer);c.setReviewedAt(clock.instant());c.setReviewComment(safeDetail(r.reviewComment(),1000));if(from==ProjectContributionStatus.DISPUTED){c.setDisputeReason(null);c.setDisputedAt(null);}ProjectContributionEventType ev=from==ProjectContributionStatus.DISPUTED?ProjectContributionEventType.DISPUTE_RESOLVED:(r.status()==ProjectContributionStatus.ACKNOWLEDGED?ProjectContributionEventType.ACKNOWLEDGED:ProjectContributionEventType.REJECTED);logContribution(c,reviewer,ev,from,c.getStatus(),safeDetail(r.reviewComment(),1000));
        CollaborationEmailEventType mail=from==ProjectContributionStatus.DISPUTED?CollaborationEmailEventType.PROJECT_CONTRIBUTION_DISPUTE_RESOLVED:CollaborationEmailEventType.PROJECT_CONTRIBUTION_REVIEWED;emailService.queueProjectUpdate(mail,c.getContributor(),reviewer,p,"CONTRIBUTION",c.getId(),c.getTitle(),r.status().name(),null);contributionRepository.saveAndFlush(c);return contribution(c);
    }
    @Override @Transactional public ProjectContributionResponse disputeContribution(UUID actorId,UUID projectId,UUID id,ProjectContributionDisputeRequest r){ResearchProject p=memberOrOwnerWritableProject(actorId,projectId);ResearchProjectContribution c=contribution(id,projectId);if(!c.getContributor().getId().equals(actorId))throw denied("Only the contributor can dispute a contribution review.");checkVersion(c.getVersion(),r.expectedVersion());if(c.getStatus()!=ProjectContributionStatus.REJECTED&&c.getStatus()!=ProjectContributionStatus.ACKNOWLEDGED)throw conflict("Only a reviewed contribution can be disputed.");ProjectContributionStatus from=c.getStatus();c.setStatus(ProjectContributionStatus.DISPUTED);c.setDisputeReason(text(r.reason(),10,1500,"Dispute reason"));c.setDisputedAt(clock.instant());logContribution(c,user(actorId),ProjectContributionEventType.DISPUTED,from,c.getStatus(),c.getDisputeReason());User reviewer=c.getReviewedBy();User recipient=reviewer!=null&&(reviewer.getId().equals(p.getOwner().getId())||isActiveMember(projectId,reviewer.getId()))?reviewer:p.getOwner();emailService.queueProjectUpdate(CollaborationEmailEventType.PROJECT_CONTRIBUTION_DISPUTED,recipient,user(actorId),p,"CONTRIBUTION",c.getId(),c.getTitle(),"DISPUTED",null);contributionRepository.saveAndFlush(c);return contribution(c);}
    @Override @Transactional(readOnly=true) public List<ProjectContributionEventResponse> contributionHistory(UUID actorId,UUID projectId,UUID id){readableProject(actorId,projectId);contribution(id,projectId);return contributionEventRepository.findAllByContribution_IdOrderByCreatedAtDescIdDesc(id,PageRequest.of(0,HISTORY_SIZE)).getContent().stream().map(e->new ProjectContributionEventResponse(e.getId(),e.getEventType(),e.getActor().getId(),e.getActor().getUsername(),e.getFromStatus(),e.getToStatus(),e.getDetail(),e.getCreatedAt())).toList();}

    // -------------------- Versioned working agreements --------------------
    @Override @Transactional(readOnly=true) public ProjectWorkingAgreementResponse getCurrentAgreement(UUID actorId,UUID projectId){readableProject(actorId,projectId);ResearchProjectWorkingAgreement a=agreementRepository.findTopByProject_IdAndStatusOrderByVersionNumberDesc(projectId,ProjectWorkingAgreementStatus.PUBLISHED).orElseThrow(()->notFound("No published Working Agreement exists for this Project."));return agreement(a);}
    @Override @Transactional(readOnly=true) public List<ProjectWorkingAgreementResponse> listAgreementVersions(UUID actorId,UUID projectId){readableProject(actorId,projectId);return agreementRepository.findAllByProject_IdOrderByVersionNumberDesc(projectId).stream().map(this::agreement).toList();}
    @Override @Transactional public ProjectWorkingAgreementResponse createAgreementDraft(UUID actorId,UUID projectId,ProjectWorkingAgreementDraftRequest r){ResearchProject p=ownedWritableProject(actorId,projectId);if(agreementRepository.findTopByProject_IdAndStatusOrderByVersionNumberDesc(projectId,ProjectWorkingAgreementStatus.DRAFT).isPresent())throw conflict("A Working Agreement draft already exists. Edit or publish it before creating another.");ResearchProjectWorkingAgreement a=new ResearchProjectWorkingAgreement();a.setProject(p);a.setCreatedBy(p.getOwner());a.setVersionNumber(agreementRepository.findMaxVersionNumber(projectId)+1);a.setTitle(text(r.title(),3,180,"Agreement title"));a.setContent(text(r.content(),20,20000,"Agreement content"));a.setStatus(ProjectWorkingAgreementStatus.DRAFT);return agreement(agreementRepository.saveAndFlush(a));}
    @Override @Transactional public ProjectWorkingAgreementResponse updateAgreementDraft(UUID actorId,UUID projectId,UUID agreementId,ProjectWorkingAgreementUpdateRequest r){ResearchProject p=ownedWritableProject(actorId,projectId);ResearchProjectWorkingAgreement a=agreement(agreementId,projectId);if(a.getStatus()!=ProjectWorkingAgreementStatus.DRAFT)throw conflict("Only a draft Working Agreement can be edited.");checkVersion(a.getVersion(),r.expectedVersion());a.setTitle(text(r.title(),3,180,"Agreement title"));a.setContent(text(r.content(),20,20000,"Agreement content"));return agreement(agreementRepository.saveAndFlush(a));}
    @Override @Transactional public ProjectWorkingAgreementResponse publishAgreement(UUID actorId,UUID projectId,UUID agreementId){ResearchProject p=ownedWritableProject(actorId,projectId);ResearchProjectWorkingAgreement a=agreement(agreementId,projectId);if(a.getStatus()!=ProjectWorkingAgreementStatus.DRAFT)throw conflict("Only a draft Working Agreement can be published.");agreementRepository.findTopByProject_IdAndStatusOrderByVersionNumberDesc(projectId,ProjectWorkingAgreementStatus.PUBLISHED).ifPresent(previous->{previous.setStatus(ProjectWorkingAgreementStatus.SUPERSEDED);agreementRepository.flush();});a.setStatus(ProjectWorkingAgreementStatus.PUBLISHED);a.setPublishedAt(clock.instant());ResearchProjectWorkingAgreement saved=agreementRepository.saveAndFlush(a);for(ResearchProjectMember m:memberRepository.findActiveMembersByProjectId(projectId)){emailService.queueProjectUpdate(CollaborationEmailEventType.PROJECT_AGREEMENT_PUBLISHED,m.getMember(),p.getOwner(),p,"WORKING_AGREEMENT",saved.getId(),saved.getTitle(),"PUBLISHED",null);}return agreement(saved);}
    @Override @Transactional public ProjectWorkingAgreementAcknowledgementResponse acknowledgeAgreement(UUID actorId,UUID projectId,UUID agreementId,ProjectWorkingAgreementAcknowledgementRequest r){
        ResearchProject p=memberOrOwnerWritableProject(actorId,projectId);if(p.getOwner().getId().equals(actorId))throw denied("The Project owner publishes the Agreement and does not acknowledge their own version.");ResearchProjectWorkingAgreement a=agreement(agreementId,projectId);if(a.getStatus()!=ProjectWorkingAgreementStatus.PUBLISHED)throw conflict("Only the current published Agreement can be acknowledged.");if(agreementRepository.findTopByProject_IdAndStatusOrderByVersionNumberDesc(projectId,ProjectWorkingAgreementStatus.PUBLISHED).map(x->!x.getId().equals(agreementId)).orElse(true))throw conflict("This Agreement version has been superseded.");if(r.status()==ProjectAgreementAcknowledgementStatus.CHANGES_REQUESTED&&(r.comment()==null||r.comment().isBlank()))throw bad("A comment is required when requesting changes.");
        User member=user(actorId);Optional<ResearchProjectWorkingAgreementAcknowledgement> existingAck=acknowledgementRepository.findByAgreement_IdAndMember_Id(agreementId,actorId);
        if(existingAck.isPresent()){if(r.expectedVersion()==null)throw bad("expectedVersion is required when updating an existing acknowledgement.");checkVersion(existingAck.get().getVersion(),r.expectedVersion());}
        else if(r.expectedVersion()!=null)throw bad("Do not send expectedVersion for a first acknowledgement.");
        ResearchProjectWorkingAgreementAcknowledgement ack=existingAck.orElseGet(()->{ResearchProjectWorkingAgreementAcknowledgement fresh=new ResearchProjectWorkingAgreementAcknowledgement();fresh.setAgreement(a);fresh.setProject(p);fresh.setMember(member);return fresh;});ack.setStatus(r.status());ack.setComment(safeDetail(r.comment(),1500));ack.setActedAt(clock.instant());ack=acknowledgementRepository.saveAndFlush(ack);ResearchProjectAgreementAcknowledgementEvent ev=new ResearchProjectAgreementAcknowledgementEvent();ev.setAgreement(a);ev.setProject(p);ev.setMember(member);ev.setEventType(r.status()==ProjectAgreementAcknowledgementStatus.ACKNOWLEDGED?ProjectAgreementAcknowledgementEventType.ACKNOWLEDGED:ProjectAgreementAcknowledgementEventType.CHANGES_REQUESTED);ev.setComment(safeDetail(r.comment(),1500));ev.setCreatedAt(clock.instant());acknowledgementEventRepository.save(ev);
        CollaborationEmailEventType mail=r.status()==ProjectAgreementAcknowledgementStatus.ACKNOWLEDGED?CollaborationEmailEventType.PROJECT_AGREEMENT_ACKNOWLEDGED:CollaborationEmailEventType.PROJECT_AGREEMENT_CHANGE_REQUESTED;emailService.queueProjectUpdate(mail,p.getOwner(),member,p,"WORKING_AGREEMENT",a.getId(),a.getTitle(),r.status().name(),null);return acknowledgement(ack);
    }
    @Override @Transactional(readOnly=true)
    public ProjectWorkingAgreementAcknowledgementPageResponse listAgreementAcknowledgements(UUID actorId,UUID projectId,UUID agreementId){
        ownedProjectForRead(actorId,projectId);
        agreement(agreementId,projectId);
        List<ResearchProjectMember> members=memberRepository.findActiveMembersByProjectId(projectId);
        List<ResearchProjectWorkingAgreementAcknowledgement> rows=acknowledgementRepository.findAllByAgreement_IdOrderByActedAtAsc(agreementId);
        Map<UUID,ResearchProjectWorkingAgreementAcknowledgement> byMember=new HashMap<>();
        rows.forEach(x->byMember.put(x.getMember().getId(),x));
        List<ProjectWorkingAgreementMemberStatusResponse> content=members.stream().map(member->{
            ResearchProjectWorkingAgreementAcknowledgement ack=byMember.get(member.getMember().getId());
            return new ProjectWorkingAgreementMemberStatusResponse(
                    member.getMember().getId(), member.getMember().getUsername(),
                    ack==null?null:ack.getStatus(), ack==null?null:ack.getComment(),
                    ack==null?null:ack.getActedAt(), ack==null?null:ack.getVersion()
            );
        }).toList();
        int acknowledged=(int)content.stream().filter(x->x.status()==ProjectAgreementAcknowledgementStatus.ACKNOWLEDGED).count();
        int requested=(int)content.stream().filter(x->x.status()==ProjectAgreementAcknowledgementStatus.CHANGES_REQUESTED).count();
        return new ProjectWorkingAgreementAcknowledgementPageResponse(content,members.size(),acknowledged,requested,members.size()-acknowledged-requested);
    }
    @Override @Transactional(readOnly=true) public List<ProjectAgreementAcknowledgementEventResponse> agreementAcknowledgementHistory(UUID actorId,UUID projectId,UUID agreementId){readableProject(actorId,projectId);agreement(agreementId,projectId);return acknowledgementEventRepository.findAllByAgreement_IdOrderByCreatedAtDescIdDesc(agreementId,PageRequest.of(0,HISTORY_SIZE)).getContent().stream().map(e->new ProjectAgreementAcknowledgementEventResponse(e.getId(),e.getEventType(),e.getMember().getId(),e.getMember().getUsername(),e.getComment(),e.getCreatedAt())).toList();}

    // Project lifecycle integration: terminal projects preserve completed work and close all other open execution records.
    @Override @Transactional public void closeOpenWorkForTerminalProject(UUID ownerId,UUID projectId){ResearchProject p=projectRepository.findOwnedByIdForUpdate(projectId,ownerId).orElseThrow(()->notFound("Project not found."));List<ResearchProjectResponsibility> rs=responsibilityRepository.findAllByProject_IdAndStatusIn(projectId,List.of(ProjectResponsibilityStatus.ASSIGNED,ProjectResponsibilityStatus.ACCEPTED,ProjectResponsibilityStatus.DECLINED,ProjectResponsibilityStatus.IN_PROGRESS));for(ResearchProjectResponsibility r:rs){ProjectResponsibilityStatus from=r.getStatus();r.setStatus(ProjectResponsibilityStatus.CANCELLED);r.setCancelledAt(clock.instant());logResponsibility(r,p.getOwner(),ProjectResponsibilityEventType.CANCELLED,from,r.getStatus(),r.getAssignee(),r.getAssignee(),"Automatically cancelled because the Project entered a terminal lifecycle state.");emailService.queueProjectUpdate(CollaborationEmailEventType.PROJECT_RESPONSIBILITY_CANCELLED,r.getAssignee(),p.getOwner(),p,"RESPONSIBILITY",r.getId(),r.getTitle(),"CANCELLED",null);}List<ResearchProjectTask> ts=taskRepository.findAllByProject_IdAndStatusIn(projectId,List.of(ProjectTaskStatus.TODO,ProjectTaskStatus.IN_PROGRESS,ProjectTaskStatus.BLOCKED,ProjectTaskStatus.IN_REVIEW,ProjectTaskStatus.CHANGES_REQUESTED));for(ResearchProjectTask t:ts){ProjectTaskStatus from=t.getStatus();cancelPendingTaskSubmission(t,p.getOwner(),"The Project entered a terminal lifecycle state before this submission was reviewed.");t.setStatus(ProjectTaskStatus.CANCELLED);t.setCancelledAt(clock.instant());logTask(t,p.getOwner(),ProjectTaskEventType.CANCELLED,from,t.getStatus(),t.getAssignee(),t.getAssignee(),"Automatically cancelled because the Project entered a terminal lifecycle state.");emailService.queueProjectUpdate(CollaborationEmailEventType.PROJECT_TASK_CANCELLED,t.getAssignee(),p.getOwner(),p,"TASK",t.getId(),t.getTitle(),"CANCELLED",null);}}

    /**
     * When a member is removed, their open assignments are handed to the Project Owner.
     * Completed/cancelled work and contribution/agreement history are left untouched.
     */
    @Override @Transactional
    public void handleMemberRemoved(UUID ownerId,UUID projectId,UUID removedMemberId){
        ResearchProject project=ownedProjectForRead(ownerId,projectId);
        User formerMember=user(removedMemberId);
        User owner=project.getOwner();
        List<ResearchProjectResponsibility> responsibilities=responsibilityRepository
                .findAllByProject_IdAndStatusIn(projectId,List.of(
                        ProjectResponsibilityStatus.ASSIGNED,
                        ProjectResponsibilityStatus.ACCEPTED,
                        ProjectResponsibilityStatus.DECLINED,
                        ProjectResponsibilityStatus.IN_PROGRESS
                ));
        for(ResearchProjectResponsibility item:responsibilities){
            if(!item.getAssignee().getId().equals(removedMemberId)) continue;
            ProjectResponsibilityStatus state=item.getStatus();
            item.setAssignee(owner);
            if(state==ProjectResponsibilityStatus.DECLINED){
                item.setStatus(ProjectResponsibilityStatus.ASSIGNED);
                item.setAcceptedAt(null);
            }
            responsibilityRepository.saveAndFlush(item);
            logResponsibility(item,owner,ProjectResponsibilityEventType.REASSIGNED,state,item.getStatus(),formerMember,owner,
                    "Automatically reassigned to the Project Owner after team membership was removed.");
            emailService.queueProjectUpdate(CollaborationEmailEventType.PROJECT_RESPONSIBILITY_REASSIGNED,
                    formerMember,owner,project,"RESPONSIBILITY",item.getId(),item.getTitle(),"REASSIGNED",null);
        }
        List<ResearchProjectTask> tasks=taskRepository.findAllByProject_IdAndStatusIn(projectId,List.of(
                ProjectTaskStatus.TODO,ProjectTaskStatus.IN_PROGRESS,ProjectTaskStatus.BLOCKED,ProjectTaskStatus.IN_REVIEW,ProjectTaskStatus.CHANGES_REQUESTED
        ));
        for(ResearchProjectTask item:tasks){
            if(!item.getAssignee().getId().equals(removedMemberId)) continue;
            ProjectTaskStatus state=item.getStatus();
            if (state == ProjectTaskStatus.IN_REVIEW) {
                cancelPendingTaskSubmission(item, owner, "The assigned member left the Project before review; the Task was reassigned.");
                item.setStatus(ProjectTaskStatus.IN_PROGRESS);
            }
            item.setAssignee(owner);
            taskRepository.saveAndFlush(item);
            logTask(item,owner,ProjectTaskEventType.REASSIGNED,state,item.getStatus(),formerMember,owner,
                    "Automatically reassigned to the Project Owner after team membership was removed.");
            emailService.queueProjectUpdate(CollaborationEmailEventType.PROJECT_TASK_REASSIGNED,
                    formerMember,owner,project,"TASK",item.getId(),item.getTitle(),"REASSIGNED",null);
        }
    }

    // -------------------- Shared authorization, validation, mapping --------------------
    private ResearchProject ownedWritableProject(UUID actorId,UUID projectId){User actor=user(actorId);ResearchProject p=projectRepository.findOwnedByIdForUpdate(projectId,actorId).orElseThrow(()->notFound("Project not found."));ensureProjectWritable(p);return p;}
    private ResearchProject ownedProjectForRead(UUID actorId,UUID projectId){user(actorId);ResearchProject p=projectRepository.findByIdAndOwner_Id(projectId,actorId).orElseThrow(()->notFound("Project not found."));return p;}
    private ResearchProject readableProject(UUID actorId,UUID projectId){user(actorId);return projectRepository.findReadableById(projectId,actorId).orElseThrow(()->notFound("Project not found or access is no longer available."));}
    private ResearchProject ownedOrMemberWritableProject(UUID actorId,UUID projectId){
        user(actorId);
        ResearchProject p=projectRepository.findReadableByIdForUpdate(projectId,actorId)
                .orElseThrow(()->notFound("Project not found or access is no longer available."));
        ensureProjectWritable(p);
        return p;
    }
    private ResearchProject memberOrOwnerWritableProject(UUID actorId,UUID projectId){return ownedOrMemberWritableProject(actorId,projectId);}
    private void ensureProjectWritable(ResearchProject p){if(p.getStatus()!=ResearchProjectStatus.DRAFT&&p.getStatus()!=ResearchProjectStatus.ACTIVE)throw conflict("Project collaboration changes are unavailable while the Project is ON_HOLD or terminal.");}
    private User user(UUID id){
        User u=userRepository.findById(id).orElseThrow(()->deniedException("Active Student or Faculty account required."));
        if(u.getAccountStatus()!=AccountStatus.ACTIVE)throw denied("Active Student or Faculty account required.");
        if(userRoleRepository.existsByUser_IdAndRole_Code(id,"ADMIN"))
            throw denied("Administrator accounts cannot manage Project collaboration records.");
        boolean student=userRoleRepository.existsByUser_IdAndRole_Code(id,"STUDENT");
        boolean faculty=userRoleRepository.existsByUser_IdAndRole_Code(id,"FACULTY");
        if(!student&&!faculty)throw denied("Only Student and Faculty accounts can access Project collaboration records.");
        return u;
    }
    private void requireActiveActor(UUID id){user(id);}
    private boolean isActiveMember(UUID projectId,UUID userId){return memberRepository.existsByProject_IdAndMember_IdAndStatus(projectId,userId,ResearchProjectMembershipStatus.ACTIVE);}
    private User eligibleAssignee(ResearchProject p,UUID userId){User u=user(userId);if(!p.getOwner().getId().equals(userId)&&!isActiveMember(p.getId(),userId))throw denied("Assignee must be the Project owner or an active team member.");return u;}
    private ResearchProjectResponsibility responsibility(UUID id,UUID projectId){return responsibilityRepository.findByIdAndProject_Id(id,projectId).orElseThrow(()->notFound("Project responsibility not found."));}
    private ResearchProjectTask task(UUID id,UUID projectId){return taskRepository.findByIdAndProject_Id(id,projectId).orElseThrow(()->notFound("Project task not found."));}
    private ResearchProjectContribution contribution(UUID id,UUID projectId){return contributionRepository.findByIdAndProject_Id(id,projectId).orElseThrow(()->notFound("Project contribution not found."));}
    private ResearchProjectWorkingAgreement agreement(UUID id,UUID projectId){return agreementRepository.findByIdAndProject_Id(id,projectId).orElseThrow(()->notFound("Working Agreement version not found."));}
    private void logResponsibility(ResearchProjectResponsibility x,User actor,ProjectResponsibilityEventType type,ProjectResponsibilityStatus from,ProjectResponsibilityStatus to,User oldAssignee,User newAssignee,String detail){ResearchProjectResponsibilityEvent e=new ResearchProjectResponsibilityEvent();e.setResponsibility(x);e.setProject(x.getProject());e.setActor(actor);e.setEventType(type);e.setFromStatus(from);e.setToStatus(to);e.setPreviousAssignee(oldAssignee);e.setNewAssignee(newAssignee);e.setDetail(detail);e.setCreatedAt(clock.instant());responsibilityEventRepository.save(e);}
    private void logTask(ResearchProjectTask x,User actor,ProjectTaskEventType type,ProjectTaskStatus from,ProjectTaskStatus to,User oldAssignee,User newAssignee,String detail){ResearchProjectTaskEvent e=new ResearchProjectTaskEvent();e.setTask(x);e.setProject(x.getProject());e.setActor(actor);e.setEventType(type);e.setFromStatus(from);e.setToStatus(to);e.setPreviousAssignee(oldAssignee);e.setNewAssignee(newAssignee);e.setDetail(detail);e.setCreatedAt(clock.instant());taskEventRepository.save(e);}
    private void logContribution(ResearchProjectContribution x,User actor,ProjectContributionEventType type,ProjectContributionStatus from,ProjectContributionStatus to,String detail){ResearchProjectContributionEvent e=new ResearchProjectContributionEvent();e.setContribution(x);e.setProject(x.getProject());e.setActor(actor);e.setEventType(type);e.setFromStatus(from);e.setToStatus(to);e.setDetail(detail);e.setCreatedAt(clock.instant());contributionEventRepository.save(e);}
    private ProjectResponsibilityResponse responsibility(ResearchProjectResponsibility x){return new ProjectResponsibilityResponse(x.getId(),x.getProject().getId(),x.getTitle(),x.getDescription(),x.getCategory(),x.getStatus(),x.getAssignee().getId(),x.getAssignee().getUsername(),x.getCreatedBy().getId(),x.getStartDate(),x.getDueDate(),x.getAcceptedAt(),x.getCompletedAt(),x.getCancelledAt(),x.getVersion(),x.getCreatedAt(),x.getUpdatedAt());}
    private ProjectTaskResponse task(ResearchProjectTask x){
        ResearcherProfile profile=researcherProfileRepository.findById(x.getAssignee().getId()).orElse(null);
        return new ProjectTaskResponse(x.getId(),x.getProject().getId(),id(x.getResponsibility()),id(x.getMilestone()),x.getTitle(),x.getDescription(),x.getAssignee().getId(),x.getAssignee().getUsername(),x.getPriority(),x.getStatus(),x.getBlockedReason(),x.getStartDate(),x.getDueDate(),x.getCompletedAt(),x.getCancelledAt(),x.getDueDate()!=null&&x.getDueDate().isBefore(businessToday())&&x.getStatus()!=ProjectTaskStatus.COMPLETED&&x.getStatus()!=ProjectTaskStatus.CANCELLED,x.getVersion(),x.getCreatedAt(),x.getUpdatedAt(),x.getRequirements(),x.getDeliverables(),x.getProgressPercentage(),profile==null?null:profile.getDisplayName(),profile==null?null:profile.getAvatarUrl(),x.getCreatedBy().getUsername());
    }
    private ProjectContributionResponse contribution(ResearchProjectContribution x){return new ProjectContributionResponse(x.getId(),x.getProject().getId(),x.getContributor().getId(),x.getContributor().getUsername(),x.getCategory(),x.getStatus(),x.getTitle(),x.getDescription(),x.getContributionDate(),id(x.getRelatedTask()),id(x.getRelatedResponsibility()),id(x.getRelatedMilestone()),x.getEvidenceReference(),id(x.getReviewedBy()),x.getReviewedAt(),x.getReviewComment(),x.getDisputeReason(),x.getDisputedAt(),x.getVersion(),x.getCreatedAt(),x.getUpdatedAt());}
    private ProjectWorkingAgreementResponse agreement(ResearchProjectWorkingAgreement a){return new ProjectWorkingAgreementResponse(a.getId(),a.getProject().getId(),a.getVersionNumber(),a.getTitle(),a.getContent(),a.getStatus(),a.getCreatedBy().getId(),a.getCreatedBy().getUsername(),a.getPublishedAt(),a.getVersion(),a.getCreatedAt(),a.getUpdatedAt());}
    private ProjectWorkingAgreementAcknowledgementResponse acknowledgement(ResearchProjectWorkingAgreementAcknowledgement a){return new ProjectWorkingAgreementAcknowledgementResponse(a.getId(),a.getAgreement().getId(),a.getMember().getId(),a.getMember().getUsername(),a.getStatus(),a.getComment(),a.getActedAt(),a.getVersion());}
    private PageRequest pageable(int page,int size){if(page<0||size<1||size>MAX_PAGE_SIZE)throw bad("Page must be non-negative and size must be between 1 and "+MAX_PAGE_SIZE+".");return PageRequest.of(page,size,Sort.by(Sort.Order.desc("createdAt"),Sort.Order.desc("id")));}
    private void validateDates(LocalDate start,LocalDate due){if(start!=null&&due!=null&&due.isBefore(start))throw bad("Due date cannot be before start date.");}
    private String text(String s,int min,int max,String label){if(s==null)throw bad(label+" is required.");String n=s.trim();if(n.length()<min||n.length()>max)throw bad(label+" must be between "+min+" and "+max+" characters.");return n;}
    private String optional(String s,int max,String label){if(s==null||s.isBlank())return null;String n=s.trim();if(n.length()>max)throw bad(label+" is too long.");return n;}
    private String safeDetail(String s,int max){return s==null||s.isBlank()?null:s.trim().substring(0,Math.min(s.trim().length(),max));}
    private void checkVersion(long actual,Long expected){if(expected==null||actual!=expected)throw conflict("The record has changed. Refresh it and retry with the current version.");}
    private boolean terminal(ProjectTaskStatus s){return s==ProjectTaskStatus.COMPLETED||s==ProjectTaskStatus.CANCELLED;}
    private UUID id(Object x){if(x==null)return null;if(x instanceof User u)return u.getId();if(x instanceof ResearchProjectResponsibility r)return r.getId();if(x instanceof ResearchProjectTask t)return t.getId();if(x instanceof ResearchProjectMilestone m)return m.getId();if(x instanceof ResearchProjectContribution c)return c.getId();return null;}
    private ResponseStatusException notFound(String m){return new ResponseStatusException(HttpStatus.NOT_FOUND,m);}
    private ResponseStatusException bad(String m){return new ResponseStatusException(HttpStatus.BAD_REQUEST,m);}
    private ResponseStatusException conflict(String m){return new ResponseStatusException(HttpStatus.CONFLICT,m);}
    private ResponseStatusException deniedException(String m){return new ResponseStatusException(HttpStatus.FORBIDDEN,m);}
    private AccessDeniedException denied(String m){return new AccessDeniedException(m);}
}
