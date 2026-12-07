<?php
require_once __DIR__ . '/helpers.php';
setApiHeaders();

jsonResponse(true, 'Campus Print Centre API v1.0', [
    'endpoints' => [
        'GET  /health.php',
        'POST /login.php',
        'POST /change_password.php',
        'POST /register_requester.php',
        'GET  /jobs_list.php?view=active|cancelled',
        'POST /job_submit.php',
        'POST /job_edit.php',
        'POST /job_cancel.php',
        'POST /job_update_status.php',
        'GET  /job_file.php?request_id={id}',
    ],
]);
