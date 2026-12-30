<%@ page contentType="text/html;charset=UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<!DOCTYPE html>
<html>
<head>
    <title>Register</title>
    <link rel="stylesheet" href="<c:url value='/css/style.css'/>">
</head>
<body>
<%@ include file="/WEB-INF/views/header.jspf" %>
<h1>Register</h1>
<form class="card" method="post" action="<c:url value='/register'/>">
    <input type="hidden" name="csrf" value="${sessionScope.csrfToken}">
    <label>Username <input name="username" value="<c:out value='${param.username}'/>" required></label>
    <span class="error"><c:out value="${errors.username}"/></span>
    <label>Password <input type="password" name="password" required></label>
    <span class="error"><c:out value="${errors.password}"/></span>
    <label>Confirm password <input type="password" name="confirm" required></label>
    <span class="error"><c:out value="${errors.confirm}"/></span>
    <button type="submit">Register</button>
</form>
</body>
</html>
