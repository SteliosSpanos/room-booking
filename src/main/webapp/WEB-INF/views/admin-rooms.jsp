<%@ page contentType="text/html;charset=UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<!DOCTYPE html>
<html>
<head>
    <title>Manage rooms</title>
    <link rel="stylesheet" href="<c:url value='/css/style.css'/>">
</head>
<body>
<%@ include file="/WEB-INF/views/header.jspf" %>
<h1>Manage rooms</h1>
<p><a href="<c:url value='/admin/rooms/form'/>">Add room</a></p>
<table>
    <tr><th>Code</th><th>Name</th><th>Type</th><th>Capacity</th><th></th><th></th></tr>
    <c:forEach var="room" items="${rooms}">
        <tr>
            <td><c:out value="${room.code}"/></td>
            <td><c:out value="${room.name}"/></td>
            <td><c:out value="${room.type}"/></td>
            <td><c:out value="${room.capacity}"/></td>
            <td><a href="<c:url value='/admin/rooms/form'><c:param name='id' value='${room.id}'/></c:url>">Edit</a></td>
            <td>
                <form method="post" action="<c:url value='/admin/rooms/delete'/>"
                      onsubmit="return confirm('Delete this room and its old bookings?')">
                    <input type="hidden" name="csrf" value="${sessionScope.csrfToken}">
                    <input type="hidden" name="id" value="${room.id}">
                    <button type="submit">Delete</button>
                </form>
            </td>
        </tr>
    </c:forEach>
</table>
</body>
</html>
