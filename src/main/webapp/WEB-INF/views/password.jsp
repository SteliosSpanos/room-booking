<%@ page contentType="text/html;charset=UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<!DOCTYPE html>
<html>
<head>
    <title>Change password</title>
    <link rel="stylesheet" href="<c:url value='/css/style.css'/>">
</head>
<body>
<%@ include file="/WEB-INF/views/header.jspf" %>
<h1>Change password</h1>
<form class="card" method="post" action="<c:url value='/password'/>">
    <input type="hidden" name="csrf" value="${sessionScope.csrfToken}">
    <label>Current password <input type="password" name="current" required></label>
    <span class="error"><c:out value="${errors.current}"/></span>
    <label>New password <input type="password" name="password" required></label>
    <span class="error"><c:out value="${errors.password}"/></span>
    <label>Confirm new password <input type="password" name="confirm" required></label>
    <span class="error"><c:out value="${errors.confirm}"/></span>
    <button type="submit">Change password</button>
</form>
</body>
</html>
