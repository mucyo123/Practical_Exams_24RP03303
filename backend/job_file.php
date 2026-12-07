<?php
require_once __DIR__ . '/helpers.php';

if (($_SERVER['REQUEST_METHOD'] ?? '') === 'OPTIONS') {
    setApiHeaders();
}

if (strtoupper($_SERVER['REQUEST_METHOD'] ?? '') !== 'GET') {
    setApiHeaders();
    jsonResponse(false, 'Method not allowed. Expected GET.', null, 405);
}

$user = requireAuth(['staff_requester', 'print_operator']);
$requestId = validatePositiveInt($_GET['request_id'] ?? null, 'Request ID');

try {
    $pdo = getDbConnection();
    $stmt = $pdo->prepare(
        'SELECT request_id, requester_id, document_title, file_path
         FROM PRINT_REQUESTS
         WHERE request_id = ? LIMIT 1'
    );
    $stmt->execute([$requestId]);
    $job = $stmt->fetch();
} catch (Throwable $e) {
    setApiHeaders();
    jsonResponse(false, 'Database error while locating print document.', null, 500);
}

if (!$job) {
    setApiHeaders();
    jsonResponse(false, 'Print request not found.', null, 404);
}

if ($user['role'] === 'staff_requester' && (int) $job['requester_id'] !== $user['user_id']) {
    setApiHeaders();
    jsonResponse(false, 'You do not have permission to access another requester\'s PDF.', null, 403);
}

$uploadRoot = realpath(UPLOAD_DIR);
$fileName = basename((string) $job['file_path']);
$fullPath = $uploadRoot ? realpath($uploadRoot . DIRECTORY_SEPARATOR . $fileName) : false;

if (!$uploadRoot || !$fullPath || strpos($fullPath, $uploadRoot) !== 0 || !is_file($fullPath)) {
    setApiHeaders();
    jsonResponse(false, 'PDF file not found on server.', null, 404);
}

$safeTitle = preg_replace('/[^a-zA-Z0-9._-]+/', '_', (string) $job['document_title']);
$downloadName = trim($safeTitle, '_') !== '' ? ($safeTitle . '.pdf') : $fileName;

while (ob_get_level() > 0) {
    ob_end_clean();
}

header('Content-Type: application/pdf');
header('Content-Disposition: inline; filename="' . $downloadName . '"');
header('Content-Length: ' . filesize($fullPath));
header('Cache-Control: private, max-age=86400');
header('Access-Control-Allow-Origin: *');

readfile($fullPath);
exit;
