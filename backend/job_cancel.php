<?php
require_once __DIR__ . '/helpers.php';
setApiHeaders();
requireMethod('POST');

$requester = requireAuth(['staff_requester']);
$input = getInputData();
$requestId = validatePositiveInt($input['request_id'] ?? null, 'Request ID');

try {
    $pdo = getDbConnection();
    $stmt = $pdo->prepare('SELECT * FROM PRINT_REQUESTS WHERE request_id = ? LIMIT 1');
    $stmt->execute([$requestId]);
    $existing = $stmt->fetch();

    if (!$existing) {
        jsonResponse(false, 'Print request not found.', null, 404);
    }

    if ((int) $existing['requester_id'] !== $requester['user_id']) {
        jsonResponse(false, 'You can only cancel your own print requests.', null, 403);
    }

    if (!empty($existing['deleted_at'])) {
        jsonResponse(false, 'This print request has already been cancelled.', null, 409);
    }

    if ($existing['status'] !== 'pending') {
        jsonResponse(false, 'Only pending print requests can be cancelled.', null, 409);
    }

    $cancelStmt = $pdo->prepare(
        "UPDATE PRINT_REQUESTS
         SET deleted_at = NOW()
         WHERE request_id = ? AND requester_id = ? AND status = 'pending' AND deleted_at IS NULL"
    );
    $cancelStmt->execute([$requestId, $requester['user_id']]);

    $fetchStmt = $pdo->prepare(
        'SELECT p.*, u.full_name AS requester_name
         FROM PRINT_REQUESTS p
         INNER JOIN USERS u ON p.requester_id = u.user_id
         WHERE p.request_id = ? LIMIT 1'
    );
    $fetchStmt->execute([$requestId]);
    $cancelled = $fetchStmt->fetch();

    jsonResponse(true, 'Print request cancelled. Record preserved in history.', [
        'job' => formatJobRow($cancelled),
    ]);
} catch (Throwable $e) {
    jsonResponse(false, 'Database error while cancelling print request.', null, 500);
}
