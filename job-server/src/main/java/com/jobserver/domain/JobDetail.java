package com.jobserver.domain;

import java.util.List;

/**
 * View model that bundles a Job with its associated user, project, and tasks.
 * Used for retrieval responses.
 */
public class JobDetail {
    private final Job job;
    private final User user;
    private final Project project;
    private final List<Task> tasks;

    public JobDetail(Job job, User user, Project project, List<Task> tasks) {
        this.job = job;
        this.user = user;
        this.project = project;
        this.tasks = tasks;
    }

    public Job getJob() { return job; }
    public User getUser() { return user; }
    public Project getProject() { return project; }
    public List<Task> getTasks() { return tasks; }
}
