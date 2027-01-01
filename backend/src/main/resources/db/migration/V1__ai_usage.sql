-- AI planner (H05): how many plans were asked for each day. No goals are stored.
-- caller is "device:<uuid>" until there are accounts, then "user:<id>"; "server" is everyone together.
CREATE TABLE ai_usage (
    caller varchar(80) NOT NULL,
    day    date        NOT NULL,
    count  integer     NOT NULL CHECK (count > 0),
    PRIMARY KEY (caller, day)
);
