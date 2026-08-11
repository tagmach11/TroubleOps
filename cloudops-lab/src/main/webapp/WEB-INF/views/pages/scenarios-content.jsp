<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %>
<section class="scenarios-page">
    <div class="page-head">
        <h1>Mission Select</h1>
        <p class="muted">두 트랙: <strong>Basic Troubleshooting</strong> (${basicScenarioCount}개 · 초급/중급/고급) — 단일 서버·서비스 중심.
            <strong>Large-Scale Infrastructure</strong> (${infraScenarioCount}개) — LB·ASG·분산·프로덕션 장애. 모든 미션 바로 시작 가능.
            <c:if test="${devMode}"><span class="badge badge-warn">DEV: 전체 오픈</span></c:if>
        </p>
        <p class="muted">총 <strong>${totalScenarios}</strong> 시나리오 ·
            <a href="${pageContext.request.contextPath}/scenarios?tier=INFRA_SCALE">대규모 인프라만 보기</a></p>
        <c:if test="${not empty filterTopic or not empty filterTier or not empty filterSeverity}">
            <p class="filter-active muted">필터:
                <c:if test="${not empty filterTopic}">주제=${filterTopic} </c:if>
                <c:if test="${not empty filterTier}">티어=${filterTier} </c:if>
                <c:if test="${not empty filterSeverity}">severity=${filterSeverity} </c:if>
                <a href="${pageContext.request.contextPath}/scenarios">초기화</a>
            </p>
        </c:if>
    </div>

    <c:if test="${empty filterTier or filterTier eq 'BEGINNER' or filterTier eq 'INTERMEDIATE' or filterTier eq 'ADVANCED'}">
    <p class="track-label muted">Basic Troubleshooting</p>
    <h2 class="tier-heading">초급 <span class="muted">(★~★★ · Level 1 Server)</span></h2>
    <div class="scenario-grid">
        <c:forEach var="card" items="${beginnerCards}">
            <%@ include file="scenario-card-fragment.jspf" %>
        </c:forEach>
    </div>

    <h2 class="tier-heading">중급 <span class="muted">(★★★ · Level 2 Cloud)</span></h2>
    <div class="scenario-grid">
        <c:forEach var="card" items="${intermediateCards}">
            <%@ include file="scenario-card-fragment.jspf" %>
        </c:forEach>
    </div>

    <h2 class="tier-heading">고급 <span class="muted">(★★★★~★★★★★)</span></h2>
    <div class="scenario-grid">
        <c:forEach var="card" items="${advancedCards}">
            <%@ include file="scenario-card-fragment.jspf" %>
        </c:forEach>
    </div>
    </c:if>

    <c:if test="${empty filterTier or filterTier eq 'INFRA_SCALE'}">
    <div class="track-divider">
        <p class="track-label">Large-Scale Infrastructure</p>
        <h2 class="tier-heading tier-heading-infra">대규모 인프라 장애</h2>
        <p class="track-intro muted">한 대만 고치면 끝나지 않습니다. <code>웹 → LB → 앱 → Redis → DB → 네트워크</code> 순으로 병목을 좁혀 가세요.
            터미널(<code>top</code>, <code>curl</code>, <code>kubectl</code> 등)과 운영 UI 모니터링을 함께 쓰는 실무형 트랙입니다.
            원하는 미션부터 골라 시작하면 됩니다.</p>
    </div>

    <h3 class="tier-subheading">Level 3 — Distributed System <span class="muted">(Auto Scaling / Redis / Queue / K8s)</span></h3>
    <div class="scenario-grid">
        <c:forEach var="card" items="${infraDistributedCards}">
            <%@ include file="scenario-card-fragment.jspf" %>
        </c:forEach>
    </div>

    <h3 class="tier-subheading">Level 4 — Production Incident <span class="muted">(트래픽 / AZ / 배포 / 연쇄 / DDoS급)</span></h3>
    <div class="scenario-grid">
        <c:forEach var="card" items="${infraProductionCards}">
            <%@ include file="scenario-card-fragment.jspf" %>
        </c:forEach>
    </div>
    </c:if>
</section>
