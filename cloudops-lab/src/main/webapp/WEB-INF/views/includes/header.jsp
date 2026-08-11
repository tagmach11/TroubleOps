<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<header class="site-header">
    <div class="brand">
        <a href="${pageContext.request.contextPath}/dashboard" class="brand-link" title="TroubleOps">
            <%@ include file="brand-wordmark.jspf" %>
        </a>
    </div>
    <nav class="site-nav">
        <a href="${pageContext.request.contextPath}/dashboard">Dashboard</a>
        <a href="${pageContext.request.contextPath}/scenarios">Scenarios</a>
    </nav>
    <c:if test="${devMode}">
        <span class="badge badge-warn dev-badge">DEV MODE</span>
    </c:if>
</header>
