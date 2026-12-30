<%@ page contentType="text/html;charset=UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<!DOCTYPE html>
<html>
<head>
    <title>Room</title>
    <link rel="stylesheet" href="<c:url value='/css/style.css'/>">
</head>
<body>
<%@ include file="/WEB-INF/views/header.jspf" %>
<h1>${empty param.id ? 'Add room' : 'Edit room'}</h1>

<%-- After a failed POST show what was typed, otherwise what is stored --%>
<c:set var="code" value="${empty errors ? room.code : param.code}"/>
<c:set var="name" value="${empty errors ? room.name : param.name}"/>
<c:set var="type" value="${empty errors ? room.type.name() : param.type}"/>
<c:set var="capacity" value="${empty errors ? room.capacity : param.capacity}"/>

<form class="card" method="post" action="<c:url value='/admin/rooms/form'/>">
    <input type="hidden" name="csrf" value="${sessionScope.csrfToken}">
    <input type="hidden" name="id" value="<c:out value='${param.id}'/>">

    <label>Code <input name="code" maxlength="20" value="<c:out value='${code}'/>" required></label>
    <span class="error"><c:out value="${errors.code}"/></span>

    <label>Name <input name="name" maxlength="100" value="<c:out value='${name}'/>" required></label>
    <span class="error"><c:out value="${errors.name}"/></span>

    <label>Type
        <select name="type">
            <c:forEach var="t" items="${types}">
                <option value="${t}" ${t.name() == type ? 'selected' : ''}>${t}</option>
            </c:forEach>
        </select>
    </label>
    <span class="error"><c:out value="${errors.type}"/></span>

    <label>Capacity <input type="number" name="capacity" min="1" value="<c:out value='${capacity}'/>" required></label>
    <span class="error"><c:out value="${errors.capacity}"/></span>

    <button type="submit">Save</button>
</form>
<p><a href="<c:url value='/admin/rooms'/>">Back to rooms</a></p>
</body>
</html>
