<?php
require_once __DIR__ . '/config.php';

function setApiHeaders(): void
{
    if (
        !headers_sent()
        && ob_get_level() === 0
        && extension_loaded('zlib')
        && stripos($_SERVER['HTTP_ACCEPT_ENCODING'] ?? '', 'gzip') !== false
    ) {
        @ob_start('ob_gzhandler');
    }

    header('Content-Type: application/json; charset=utf-8');
    header('Access-Control-Allow-Origin: *');
    header('Access-Control-Allow-Methods: GET, POST, OPTIONS');
    header('Access-Control-Allow-Headers: Content-Type, Authorization');

    if (($_SERVER['REQUEST_METHOD'] ?? '') === 'OPTIONS') {
        http_response_code(204);
        exit;
    }
}

function jsonResponse(bool $success, string $message, $data = null, int $statusCode = 200): void
{
    http_response_code($statusCode);
    $payload = [
        'success' => $success,
        'message' => $message,
    ];
    if ($data !== null) {
        $payload['data'] = $data;
    }
    echo json_encode($payload, JSON_UNESCAPED_SLASHES | JSON_UNESCAPED_UNICODE);
    exit;
}

function requireMethod(string $method): void
{
    if (strtoupper($_SERVER['REQUEST_METHOD'] ?? '') !== strtoupper($method)) {
        jsonResponse(false, "Method not allowed. Expected {$method}.", null, 405);
    }
}

function getInputData(): array
{
    $contentType = $_SERVER['CONTENT_TYPE'] ?? '';
    if (stripos($contentType, 'application/json') !== false) {
        $raw = file_get_contents('php://input');
        $decoded = json_decode($raw ?: '', true);
        if (is_array($decoded)) {
            return $decoded;
        }
        jsonResponse(false, 'Malformed JSON request body.', null, 400);
    }
    return $_POST;
}

function base64UrlEncode(string $data): string
{
    return rtrim(strtr(base64_encode($data), '+/', '-_'), '=');
}

function base64UrlDecode(string $data): string|false
{
    $remainder = strlen($data) % 4;
    if ($remainder) {
        $data .= str_repeat('=', 4 - $remainder);
    }
    return base64_decode(strtr($data, '-_', '+/'), true);
}

function createAuthToken(array $user): string
{
    $header = base64UrlEncode(json_encode(['alg' => 'HS256', 'typ' => 'JWT']));
    $now = time();
    $payload = base64UrlEncode(json_encode([
        'sub'      => (int) $user['user_id'],
        'username' => $user['username'],
        'role'     => $user['role'],
        'iat'      => $now,
        'exp'      => $now + API_TOKEN_TTL_SECONDS,
    ]));

    $signature = base64UrlEncode(
        hash_hmac('sha256', "{$header}.{$payload}", API_TOKEN_SECRET, true)
    );

    return "{$header}.{$payload}.{$signature}";
}

function verifyAuthToken(string $token): ?array
{
    $parts = explode('.', trim($token));
    if (count($parts) !== 3) {
        return null;
    }

    [$header, $payload, $signature] = $parts;
    $expectedSig = base64UrlEncode(
        hash_hmac('sha256', "{$header}.{$payload}", API_TOKEN_SECRET, true)
    );

    if (!hash_equals($expectedSig, $signature)) {
        return null;
    }

    $decoded = base64UrlDecode($payload);
    if ($decoded === false) {
        return null;
    }

    $claims = json_decode($decoded, true);
    if (!is_array($claims) || empty($claims['sub']) || empty($claims['exp'])) {
        return null;
    }

    if ((int) $claims['exp'] < time()) {
        return null;
    }

    return $claims;
}

function getBearerToken(): ?string
{
    $authHeader = $_SERVER['HTTP_AUTHORIZATION']
        ?? $_SERVER['REDIRECT_HTTP_AUTHORIZATION']
        ?? '';

    if ($authHeader === '' && function_exists('apache_request_headers')) {
        $headers = apache_request_headers();
        foreach ($headers as $key => $value) {
            if (strcasecmp($key, 'Authorization') === 0) {
                $authHeader = $value;
                break;
            }
        }
    }

    if (preg_match('/Bearer\s+(\S+)/i', $authHeader, $matches)) {
        return $matches[1];
    }

    if (!empty($_GET['token']) && is_string($_GET['token'])) {
        return trim($_GET['token']);
    }

    return null;
}

function requireAuth(array $allowedRoles = []): array
{
    $token = getBearerToken();
    if (!$token) {
        jsonResponse(false, 'Authentication required. Please sign in.', null, 401);
    }

    $claims = verifyAuthToken($token);
    if (!$claims) {
        jsonResponse(false, 'Session expired or invalid token. Please sign in again.', null, 401);
    }

    try {
        $pdo = getDbConnection();
        $stmt = $pdo->prepare(
            'SELECT user_id, full_name, username, role FROM USERS WHERE user_id = ? LIMIT 1'
        );
        $stmt->execute([(int) $claims['sub']]);
        $user = $stmt->fetch();
    } catch (Throwable $e) {
        jsonResponse(false, 'Database connection error.', null, 500);
    }

    if (!$user) {
        jsonResponse(false, 'Authenticated account no longer exists.', null, 401);
    }

    if (!empty($allowedRoles) && !in_array($user['role'], $allowedRoles, true)) {
        jsonResponse(false, 'Permission denied for your user role.', null, 403);
    }

    $user['user_id'] = (int) $user['user_id'];
    return $user;
}

function validatePositiveInt($value, string $fieldName, int $max = 100000): int
{
    if ($value === null || $value === '' || filter_var($value, FILTER_VALIDATE_INT) === false) {
        jsonResponse(false, "{$fieldName} must be a whole number.", null, 400);
    }
    $intVal = (int) $value;
    if ($intVal < 1 || $intVal > $max) {
        jsonResponse(false, "{$fieldName} must be between 1 and {$max}.", null, 400);
    }
    return $intVal;
}

function validatePdfUpload(array $file): void
{
    if (!isset($file['error']) || is_array($file['error'])) {
        jsonResponse(false, 'Invalid PDF file upload payload.', null, 400);
    }

    if ($file['error'] !== UPLOAD_ERR_OK) {
        $msg = match ($file['error']) {
            UPLOAD_ERR_INI_SIZE, UPLOAD_ERR_FORM_SIZE => 'Uploaded PDF exceeds maximum allowed file size (10 MB).',
            UPLOAD_ERR_NO_FILE => 'Please attach a PDF document.',
            default => 'Failed to upload PDF file (error code ' . $file['error'] . ').',
        };
        jsonResponse(false, $msg, null, 400);
    }

    if (empty($file['size']) || (int) $file['size'] > MAX_PDF_SIZE_BYTES) {
        jsonResponse(false, 'PDF file must be non-empty and at most 10 MB.', null, 400);
    }

    $originalName = $file['name'] ?? '';
    $ext = strtolower(pathinfo($originalName, PATHINFO_EXTENSION));
    if ($ext !== 'pdf') {
        jsonResponse(false, 'Only PDF (.pdf) documents are accepted.', null, 400);
    }

    $handle = @fopen($file['tmp_name'], 'rb');
    if (!$handle) {
        jsonResponse(false, 'Unable to read uploaded PDF file.', null, 500);
    }
    $headerBytes = fread($handle, 5);
    fclose($handle);

    if ($headerBytes !== '%PDF-') {
        jsonResponse(false, 'Uploaded file is not a valid PDF document.', null, 400);
    }
}

function saveUploadedPdf(array $file, int $userId): string
{
    if (!is_dir(UPLOAD_DIR) && !mkdir(UPLOAD_DIR, 0755, true)) {
        jsonResponse(false, 'Server could not prepare upload directory.', null, 500);
    }

    $randomHex = bin2hex(random_bytes(6));
    $safeName = sprintf('req_%d_%s_%s.pdf', $userId, date('Ymd_His'), $randomHex);
    $destPath = UPLOAD_DIR . DIRECTORY_SEPARATOR . $safeName;

    $moved = is_uploaded_file($file['tmp_name'])
        ? move_uploaded_file($file['tmp_name'], $destPath)
        : rename($file['tmp_name'], $destPath);

    if (!$moved) {
        jsonResponse(false, 'Failed to store uploaded PDF on server.', null, 500);
    }

    return 'uploads/' . $safeName;
}

function formatJobRow(array $row): array
{
    $isCancelled = !empty($row['deleted_at']);
    $statusLabels = [
        'pending'     => 'Pending',
        'in_progress' => 'In Progress',
        'ready'       => 'Ready',
    ];
    $modeLabels = [
        'black_and_white' => 'Black & White',
        'colour'          => 'Colour',
    ];

    return [
        'request_id'         => (int) $row['request_id'],
        'requester_id'       => (int) $row['requester_id'],
        'requester_name'     => $row['requester_name'] ?? '',
        'document_title'     => $row['document_title'],
        'page_count'         => (int) $row['page_count'],
        'copies'             => (int) $row['copies'],
        'print_mode'         => $row['print_mode'],
        'print_mode_label'   => $modeLabels[$row['print_mode']] ?? $row['print_mode'],
        'file_path'          => $row['file_path'],
        'file_name'          => basename($row['file_path']),
        'status'             => $row['status'],
        'display_status'     => $isCancelled ? 'Cancelled' : ($statusLabels[$row['status']] ?? $row['status']),
        'is_cancelled'       => $isCancelled,
        'created_at'         => $row['created_at'],
        'deleted_at'         => $row['deleted_at'],
    ];
}
