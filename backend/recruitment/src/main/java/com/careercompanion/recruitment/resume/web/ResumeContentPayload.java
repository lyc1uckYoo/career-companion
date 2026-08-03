package com.careercompanion.recruitment.resume.web;

import com.careercompanion.recruitment.resume.application.ResumeContentCommand;
import com.careercompanion.recruitment.resume.domain.ResumeTemplateCode;

import java.util.List;

interface ResumeContentPayload {

    String title();

    String description();

    ResumeTemplateCode templateCode();

    String name();

    String phone();

    String email();

    String targetPosition();

    String avatarUrl();

    List<ResumeEducationRequest> education();

    List<ResumeExperienceRequest> experience();

    List<ResumeSkillRequest> skills();

    default ResumeContentCommand toCommand() {
        return new ResumeContentCommand(
                title(),
                description(),
                templateCode(),
                name(),
                phone(),
                email(),
                targetPosition(),
                avatarUrl(),
                education().stream().map(ResumeEducationRequest::toCommand).toList(),
                experience().stream().map(ResumeExperienceRequest::toCommand).toList(),
                skills().stream().map(ResumeSkillRequest::name).toList()
        );
    }
}
