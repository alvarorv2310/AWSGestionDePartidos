package com.equipo;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.RequestHandler;
import com.amazonaws.services.lambda.runtime.events.APIGatewayV2HTTPEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayV2HTTPResponse;
import com.fasterxml.jackson.databind.ObjectMapper;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.*;

import java.util.*;

public class GestionPartidosLambda implements RequestHandler<APIGatewayV2HTTPEvent, APIGatewayV2HTTPResponse> {

    private final DynamoDbClient dynamoDb = DynamoDbClient.create();
    private final ObjectMapper mapper = new ObjectMapper();
    private final String tabla = "Partidos";

    @Override
    public APIGatewayV2HTTPResponse handleRequest(APIGatewayV2HTTPEvent event, Context context) {

        try {
            String method = event.getRequestContext().getHttp().getMethod();
            String path = event.getRawPath();

            if (method.equals("POST") && path.equals("/partidos")) {
                return crearPartido(event);
            }

            if (method.equals("GET") && path.equals("/partidos")) {
                return obtenerTodos();
            }

            if (method.equals("GET") && path.startsWith("/partidos/")) {
                return obtenerPorId(path);
            }

            if (method.equals("PUT") && path.startsWith("/partidos/")) {
                return actualizarPartido(event, path);
            }

            if (method.equals("DELETE") && path.startsWith("/partidos/")) {
                return eliminarPartido(path);
            }

            return respuesta(400, "{\"error\":\"Ruta no válida\"}");

        } catch (Exception e) {
            return respuesta(500, "{\"error\":\"Error interno: " + e.getMessage() + "\"}");
        }
    }

    // ========================= POST =========================

    private APIGatewayV2HTTPResponse crearPartido(APIGatewayV2HTTPEvent event) throws Exception {

        Map<String, Object> body = mapper.readValue(event.getBody(), Map.class);

        String id = body.get("id").toString();
        String equipoLocal = body.get("equipoLocal").toString();
        String equipoVisitante = body.get("equipoVisitante").toString();

        Map<String, AttributeValue> item = new HashMap<>();
        item.put("id", AttributeValue.builder().s(id).build());
        item.put("equipoLocal", AttributeValue.builder().s(equipoLocal).build());
        item.put("equipoVisitante", AttributeValue.builder().s(equipoVisitante).build());

        PutItemRequest request = PutItemRequest.builder()
                .tableName(tabla)
                .item(item)
                .build();

        dynamoDb.putItem(request);

        return respuesta(201, "{\"message\":\"Partido creado\",\"id\":\"" + id + "\"}");
    }

    // ========================= GET TODOS =========================

    private APIGatewayV2HTTPResponse obtenerTodos() throws Exception {

        ScanRequest scanRequest = ScanRequest.builder()
                .tableName(tabla)
                .build();

        ScanResponse response = dynamoDb.scan(scanRequest);

        List<Map<String, String>> partidos = new ArrayList<>();

        for (Map<String, AttributeValue> item : response.items()) {

            Map<String, String> partido = new HashMap<>();
            partido.put("id", item.get("id").s());
            partido.put("equipoLocal", item.get("equipoLocal").s());
            partido.put("equipoVisitante", item.get("equipoVisitante").s());

            partidos.add(partido);
        }

        return respuesta(200, mapper.writeValueAsString(partidos));
    }

    // ========================= GET POR ID =========================

    private APIGatewayV2HTTPResponse obtenerPorId(String path) throws Exception {

        String id = path.split("/")[2];

        Map<String, AttributeValue> key = Map.of(
                "id", AttributeValue.builder().s(id).build()
        );

        GetItemRequest request = GetItemRequest.builder()
                .tableName(tabla)
                .key(key)
                .build();

        GetItemResponse response = dynamoDb.getItem(request);

        if (!response.hasItem()) {
            return respuesta(404, "{\"error\":\"Partido no encontrado\",\"id\":\"" + id + "\"}");
        }

        Map<String, String> partido = new HashMap<>();
        partido.put("id", response.item().get("id").s());
        partido.put("equipoLocal", response.item().get("equipoLocal").s());
        partido.put("equipoVisitante", response.item().get("equipoVisitante").s());

        return respuesta(200, mapper.writeValueAsString(partido));
    }

    // ========================= PUT =========================

    private APIGatewayV2HTTPResponse actualizarPartido(APIGatewayV2HTTPEvent event, String path) throws Exception {

        String id = path.split("/")[2];

        Map<String, Object> body = mapper.readValue(event.getBody(), Map.class);

        String equipoLocal = body.get("equipoLocal").toString();
        String equipoVisitante = body.get("equipoVisitante").toString();

        UpdateItemRequest request = UpdateItemRequest.builder()
                .tableName(tabla)
                .key(Map.of("id", AttributeValue.builder().s(id).build()))
                .updateExpression("SET equipoLocal = :el, equipoVisitante = :ev")
                .expressionAttributeValues(Map.of(
                        ":el", AttributeValue.builder().s(equipoLocal).build(),
                        ":ev", AttributeValue.builder().s(equipoVisitante).build()
                ))
                .build();

        dynamoDb.updateItem(request);

        return respuesta(200, "{\"message\":\"Partido actualizado\",\"id\":\"" + id + "\"}");
    }

    // ========================= DELETE =========================

    private APIGatewayV2HTTPResponse eliminarPartido(String path) {

        String id = path.split("/")[2];

        DeleteItemRequest request = DeleteItemRequest.builder()
                .tableName(tabla)
                .key(Map.of("id", AttributeValue.builder().s(id).build()))
                .build();

        dynamoDb.deleteItem(request);

        return respuesta(200, "{\"message\":\"Partido eliminado\",\"id\":\"" + id + "\"}");
    }

    // ========================= RESPUESTA =========================

    private APIGatewayV2HTTPResponse respuesta(int status, String body) {
        return APIGatewayV2HTTPResponse.builder()
                .withStatusCode(status)
                .withBody(body)
                .withHeaders(Map.of("Content-Type", "application/json"))
                .build();
    }
}