package kaasu_creator.service;

import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Service;

import kaasu_creator.model.Job;
import kaasu_creator.repository.JobRepository;

@Service
public class JobService {

    private final JobRepository repository;

    public JobService(JobRepository repository) {
        this.repository = repository;
    }

    public void addJob(Job job) {
        repository.save(job);
    }

    public int updateJob(Job job) {
        return repository.update(job);
    }

    public int deleteJob(Long id, Long userId) {
        return repository.deleteByIdAndUserId(id, userId);
    }

    public List<Job> getJobsByUser(Long userId) {
        return repository.findByUserId(userId);
    }

    public List<Job> getJobsWithSummary(Long userId) {
        return repository.findWithSummaryByUserId(userId);
    }

    public Optional<Job> getJobByIdAndUser(Long id, Long userId) {
        return repository.findByIdAndUserId(id, userId);
    }
}
