package com.cloudops.lab.model;

import com.cloudops.lab.scenario.ScenarioHint;

public class Scenario {

    private int id;
    private String title;
    private String code;
    private int difficulty;
    private String severity;
    private String description;
    private String customerReport;
    private String serviceName;
    private String browserSymptom;
    private ScenarioHint[] hintDetails;
    private String tierCode;
    private String tierLabel;

    public Scenario() {
    }

    public Scenario(int id, String title, String code, int difficulty, String severity,
                    String description, String customerReport, String serviceName,
                    String browserSymptom, ScenarioHint[] hintDetails) {
        this(id, title, code, difficulty, severity, description, customerReport, serviceName,
                browserSymptom, hintDetails, null, null);
    }

    public Scenario(int id, String title, String code, int difficulty, String severity,
                    String description, String customerReport, String serviceName,
                    String browserSymptom, ScenarioHint[] hintDetails, String tierCode, String tierLabel) {
        this.id = id;
        this.title = title;
        this.code = code;
        this.difficulty = difficulty;
        this.severity = severity;
        this.description = description;
        this.customerReport = customerReport;
        this.serviceName = serviceName;
        this.browserSymptom = browserSymptom;
        this.hintDetails = hintDetails != null ? hintDetails : new ScenarioHint[0];
        this.tierCode = tierCode;
        this.tierLabel = tierLabel;
    }

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getCode() {
        return code;
    }

    public void setCode(String code) {
        this.code = code;
    }

    public int getDifficulty() {
        return difficulty;
    }

    public void setDifficulty(int difficulty) {
        this.difficulty = difficulty;
    }

    public String getSeverity() {
        return severity;
    }

    public void setSeverity(String severity) {
        this.severity = severity;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getCustomerReport() {
        return customerReport;
    }

    public void setCustomerReport(String customerReport) {
        this.customerReport = customerReport;
    }

    public String getServiceName() {
        return serviceName;
    }

    public void setServiceName(String serviceName) {
        this.serviceName = serviceName;
    }

    public String getBrowserSymptom() {
        return browserSymptom;
    }

    public void setBrowserSymptom(String browserSymptom) {
        this.browserSymptom = browserSymptom;
    }

    public ScenarioHint[] getHintDetails() {
        return hintDetails;
    }

    public void setHintDetails(ScenarioHint[] hintDetails) {
        this.hintDetails = hintDetails;
    }

    /** Legacy: first-line actions only (API compatibility). */
    public String[] getHints() {
        if (hintDetails == null || hintDetails.length == 0) {
            return new String[0];
        }
        String[] out = new String[hintDetails.length];
        for (int i = 0; i < hintDetails.length; i++) {
            out[i] = hintDetails[i].getAction();
        }
        return out;
    }

    public void setHints(String[] ignored) {
        // no-op; hints come from ScenarioHintLibrary
    }

    public String getTierCode() {
        return tierCode;
    }

    public String getTierLabel() {
        return tierLabel;
    }

    public String difficultyStars() {
        StringBuilder sb = new StringBuilder();
        for (int i = 1; i <= 5; i++) {
            sb.append(i <= difficulty ? "★" : "☆");
        }
        return sb.toString();
    }
}
