<%@ page contentType="text/html;charset=UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<!DOCTYPE html>
<html>
<head>
    <title>Week calendar</title>
    <link rel="stylesheet" href="<c:url value='/css/style.css'/>">
</head>
<body>
<%@ include file="/WEB-INF/views/header.jspf" %>
<h1>Week calendar</h1>

<%-- Choosing a room changes nothing, so it uses GET --%>
<form method="get" action="<c:url value='/rooms/calendar'/>">
    <label>Room
        <select name="roomId" required>
            <option value="">Choose a room</option>
            <c:forEach var="room" items="${rooms}">
                <option value="${room.id}" ${room.id == selectedRoomId ? 'selected' : ''}>
                    <c:out value="${room.code}"/> · <c:out value="${room.name}"/>
                </option>
            </c:forEach>
        </select>
    </label>
    <span class="error"><c:out value="${errors.roomId}"/></span>
    <label>Week of <input type="date" name="date" value="${monday}"></label>
    <span class="error"><c:out value="${errors.date}"/></span>
    <button type="submit">Show</button>
</form>

<c:if test="${not empty grid}">
    <p>
        <a href="<c:url value='/rooms/calendar'><c:param name='roomId' value='${selectedRoomId}'/><c:param name='date' value='${previousWeek}'/></c:url>">Previous week</a>
        |
        <a href="<c:url value='/rooms/calendar'><c:param name='roomId' value='${selectedRoomId}'/><c:param name='date' value='${nextWeek}'/></c:url>">Next week</a>
    </p>
    <table class="calendar">
        <tr>
            <th>Time</th>
            <c:forEach var="day" items="${days}">
                <th>${day.dayOfWeek}<br>${day}</th>
            </c:forEach>
        </tr>
        <c:forEach var="row" items="${grid}">
            <tr>
                <th>${row.key}</th>
                <c:forEach var="booked" items="${row.value}">
                    <td class="${booked ? 'booked' : ''}">${booked ? 'Booked' : ''}</td>
                </c:forEach>
            </tr>
        </c:forEach>
    </table>
</c:if>
</body>
</html>
