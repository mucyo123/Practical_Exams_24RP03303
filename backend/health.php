<?php
require_once __DIR__ . '/helpers.php';
setApiHeaders();
requireMethod('GET');

try {
    $pdo = getDbConnection();
    $pdo->query('SELECT 1');
    jsonResponse(true, 'Campus Print Centre API and MySQL database are online.');
} catch (Throwable $e) {
    jsonResponse(false, 'API reachable, but database connection failed.', null, 500);
}
