<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<section class="dashboard-page">
    <div class="page-hero glass-panel">
        <h1>Cloud Troubleshooting Simulator</h1>
        <p class="muted">Linux &amp; AWS 장애 대응을 가상 터미널과 운영 센터 UI에서 연습합니다. 실제 Shell/AWS에는 연결하지 않습니다.</p>
        <div class="hero-actions">
            <a class="btn btn-primary" href="${pageContext.request.contextPath}/scenarios">시나리오 선택</a>
            <a class="btn btn-ghost" href="${pageContext.request.contextPath}/game/1">Incident #001 바로 시작</a>
        </div>
    </div>

    <div class="stat-grid stat-grid-dashboard">
        <div class="stat-card glass-panel stat-card-completed">
            <div class="stat-label">Completed</div>
            <div class="stat-metric-row">
                <div class="stat-value-lg">
                    ${completedCount}<span class="stat-value-denom"> / ${totalScenarios}</span>
                </div>
                <div class="stat-pct">${completionPercent}%</div>
            </div>
            <div class="progress-bar" role="progressbar" aria-valuenow="${completionPercent}" aria-valuemin="0" aria-valuemax="100">
                <div class="progress-bar-fill" style="width: ${completionPercent}%"></div>
            </div>
        </div>
        <div class="stat-card glass-panel stat-card-metric">
            <div class="stat-label">Average Score</div>
            <div class="stat-value-lg">${averageScore}</div>
            <div class="stat-caption muted"><c:out value="${averageScoreTrend}"/></div>
        </div>
        <div class="stat-card glass-panel stat-card-metric">
            <div class="stat-label">Best Score</div>
            <div class="stat-value-lg">${bestScore}</div>
            <div class="stat-caption muted">
                <c:choose>
                    <c:when test="${bestScore > 0}">개인 최고 기록</c:when>
                    <c:otherwise>&nbsp;</c:otherwise>
                </c:choose>
            </div>
        </div>
        <div class="stat-card glass-panel stat-card-metric">
            <div class="stat-label">Resolution Time (est.)</div>
            <div class="stat-value-lg mono">${totalTime}</div>
            <div class="stat-caption muted">완료 미션 기준 추정</div>
        </div>
    </div>

    <div class="glass-panel panel-block weekly-goal-block">
        <div class="stat-label">이번 주 학습 목표</div>
        <p class="muted weekly-goal-desc">신입/onboarding 기준 권장: 주 <strong>${weeklyGoal}개</strong> 미션 완료</p>
        <div class="stat-metric-row">
            <div class="stat-value-lg">${weeklyCompleted}<span class="stat-value-denom"> / ${weeklyGoal}</span></div>
            <c:set var="weekPct" value="${weeklyGoal > 0 ? (weeklyCompleted * 100) / weeklyGoal : 0}"/>
            <div class="stat-pct">${weekPct > 100 ? 100 : weekPct}%</div>
        </div>
        <div class="progress-bar progress-bar-goal">
            <div class="progress-bar-fill progress-bar-fill-goal" style="width: ${weekPct > 100 ? 100 : weekPct}%"></div>
        </div>
    </div>

    <div class="dashboard-section">
        <div class="section-head">
            <h2>카테고리 미리보기</h2>
            <p class="muted">Basic ${basicScenarioCount} + 대규모 인프라 ${infraScenarioCount} (총 ${totalScenarios})</p>
        </div>
        <div class="topic-grid">
            <c:forEach var="tp" items="${topicPreviews}">
                <a class="topic-card glass-panel" href="${pageContext.request.contextPath}/scenarios?topic=${tp.code}">
                    <span class="topic-card-title">${tp.label}</span>
                    <span class="topic-card-count">${tp.total}개</span>
                    <span class="topic-card-done muted">완료 ${tp.completed} / ${tp.total}</span>
                    <ul class="topic-samples">
                        <c:forEach var="sample" items="${tp.sampleTitles}">
                            <li><c:out value="${sample}"/></li>
                        </c:forEach>
                    </ul>
                    <span class="topic-card-link">전체 보기 &rarr;</span>
                </a>
            </c:forEach>
        </div>
    </div>
</section>
