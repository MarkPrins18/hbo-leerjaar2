package routes

import authenticatedUserId
import requireAuthentication
import io.ktor.http.HttpStatusCode
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.*
import contracts.requests.ProblemReportRequest
import services.ProblemReportService

fun Route.problemReportRoutes(problemReportService: ProblemReportService) {
    requireAuthentication {
        post("/problem-reports") {
            val userId = call.authenticatedUserId()
            val request = call.receive<ProblemReportRequest>()
            call.respond(HttpStatusCode.Created, problemReportService.createProblemReport(userId, request))
        }
    }
}
