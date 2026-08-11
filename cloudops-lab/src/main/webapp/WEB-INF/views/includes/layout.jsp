<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<!DOCTYPE html>
<html lang="ko">
<head>
    <meta charset="UTF-8"/>
    <meta http-equiv="Cache-Control" content="no-cache, no-store, must-revalidate"/>
    <meta name="viewport" content="width=device-width, initial-scale=1.0"/>
    <%@ include file="asset-version.jspf" %>
    <title><c:out value="${pageTitle}"/> · TroubleOps</title>
    <link rel="preconnect" href="https://fonts.googleapis.com"/>
    <link rel="preconnect" href="https://fonts.gstatic.com" crossorigin/>
    <link href="https://fonts.googleapis.com/css2?family=IBM+Plex+Mono:wght@400;500&family=Inter:wght@400;500;600;700&display=swap" rel="stylesheet"/>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/css/cloudops.css?v=${assetVer}"/>
    <c:if test="${not empty extraCss}">
        <link rel="stylesheet" href="${pageContext.request.contextPath}${extraCss}"/>
    </c:if>
</head>
<body class="app-body">
<c:if test="${not empty showShellNav and showShellNav}">
    <%@ include file="header.jsp" %>
</c:if>
<main class="app-main">
    <jsp:include page="${contentPage}"/>
</main>
<c:if test="${not empty extraJs}">
    <script src="${pageContext.request.contextPath}${extraJs}"></script>
</c:if>
</body>
</html>
