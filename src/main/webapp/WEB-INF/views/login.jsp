<%@ page contentType="text/html;charset=UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<!DOCTYPE html>
<html>
<head>
    <title>Login</title>
    <link rel="stylesheet" href="<c:url value='/css/style.css'/>">
</head>
<body>
<%@ include file="/WEB-INF/views/header.jspf" %>
<h1>Login</h1>
<c:if test="${not empty error}">
    <p class="error"><c:out value="${error}"/></p>
</c:if>
<form class="card" method="post" action="<c:url value='/login'/>">
    <input type="hidden" name="csrf" value="${sessionScope.csrfToken}">
    <label>Username <input name="username" value="<c:out value='${param.username}'/>" required></label>
    <label>Password <input type="password" name="password" required></label>
    <button type="submit">Login</button>
</form>
</body>
</html>
