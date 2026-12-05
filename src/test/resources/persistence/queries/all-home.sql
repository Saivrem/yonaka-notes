SELECT json_array('recent', path, uuid, hex(cover), opened) FROM recent
UNION ALL SELECT json_array('position', uuid, page_index) FROM notebook_position
ORDER BY 1;
