package com.teamboard.project.application;

/**
 * Fields a client may set on a project.
 *
 * @param name display name
 * @param description description
 * @param archived whether the project is archived (ignored on create)
 */
public record ProjectCommand(String name, String description, boolean archived) {}
