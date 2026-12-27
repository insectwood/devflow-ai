# eval-08 — findings

## Finding 1

- kind: CONTRADICTION
- severity: ERROR
- requirements: REQ-003, REQ-004

REQ-003は与信限度額を超える受注は登録できないとし、REQ-004は営業課長の承認があれば登録できるとしている。承認による例外を正とするか決め、REQ-003に例外条件を明記する必要がある。あわせて、超過受注を承認前はどの状態で保持するかも決める必要がある。

## Finding 2

- kind: CONTRADICTION
- severity: ERROR
- requirements: REQ-009, REQ-024

出荷指示の締め時刻が、REQ-009では17時、REQ-024では15時となっている。どちらを正とするか決める必要がある。あわせて、締め時刻ちょうどの扱い、休業日に登録した受注の扱い、営業日カレンダーの管理、承認待ちの受注で基準とする時刻（登録時か承認時か）も定義する。

## Finding 3

- kind: CONTRADICTION
- severity: ERROR
- requirements: REQ-026, REQ-027

REQ-026は24時間365日の無停止利用を求めるが、REQ-027は毎日2時から4時の停止を定めている。停止を許容して稼働時間を見直すか、無停止でバックアップする方式にするかを決める必要がある。

## Finding 4

- kind: MISSING
- severity: ERROR
- requirements: REQ-009, REQ-019

請求書は「出荷した受注」が対象だが、出荷実績を登録する機能がない。誰がいつ出荷を登録するか（外部システム連携を含む）、分割出荷や欠品時の扱いを定義する必要がある。

## Finding 5

- kind: MISSING
- severity: ERROR
- requirements: REQ-005, REQ-013, REQ-017

在庫数の照会と発注案の作成は在庫管理を前提とするが、在庫を増減・訂正する要件がない。入荷・出荷・引当・棚卸調整による更新の時点、照会で示す数が実在庫か引当可能数か、在庫不足の受注を登録できるかを定義する必要がある。

## Finding 6

- kind: AMBIGUOUS
- severity: ERROR
- requirements: REQ-003, REQ-004

与信判定の「未回収額」の範囲が未定義である。未請求の出荷分、未出荷の受注、承認待ちの受注、入金済みで未消込の額を含むか、金額は税込か税抜か、値引後かを決める必要がある。同じ取引先の受注が同時に登録される場合の判定方法も決める。

## Finding 7

- kind: MISSING
- severity: ERROR
- requirements: REQ-004, REQ-023

営業課長の承認について、申請、通知、承認・差戻し・却下の操作、不在時の代理、承認後に内容を変更した場合の再承認が定義されていない。与信超過と値引超過が同時に起きる場合の承認の進め方も決める必要がある。

## Finding 8

- kind: AMBIGUOUS
- severity: ERROR
- requirements: REQ-004, REQ-006, REQ-007, REQ-009, REQ-010, REQ-011, REQ-023

受注の状態（承認待ち、登録、確定、出荷指示済、出荷済、請求済、取消など）と遷移条件が未定義である。特にREQ-023の「確定」は他の「登録」との違いが不明である。承認前の受注について、登録の可否、出荷指示や注文請書の対象にするかも決める必要がある。

## Finding 9

- kind: MISSING
- severity: WARN
- requirements: REQ-003, REQ-006, REQ-011, REQ-023

受注の数量を変更すると受注金額が変わるが、与信限度額の再確認と値引承認の要否が定義されていない。変更時に再判定するか、超過した場合の扱い、発行済みの注文請書の再発行要否を決める必要がある。

## Finding 10

- kind: MISSING
- severity: WARN
- requirements: REQ-006, REQ-007, REQ-019

出荷指示後の受注の変更・取消、返品への対応が定められていない。一切不可とするか、別の手続き（出荷指示の取消、返品・赤伝処理など）を設けるかを決める必要がある。取引先や商品の訂正方法も定義する。

## Finding 11

- kind: AMBIGUOUS
- severity: WARN
- requirements: REQ-001, REQ-006

受注の入力条件が未定義である。必須項目、1受注に複数明細を持てるか、数量の下限・上限と小数の可否、希望納期に指定できる日付、入力誤り時の扱いを決める必要がある。

## Finding 12

- kind: AMBIGUOUS
- severity: INFO
- requirements: REQ-002, REQ-030

受注番号の形式、桁数、採番の単位（年度ごとのリセットの有無）、欠番の許容、現行システムの番号を引き継ぐかを確認する必要がある。

## Finding 13

- kind: AMBIGUOUS
- severity: WARN
- requirements: REQ-008

「できるだけ早く」納期を回答という要件は判定できず、システムの機能も不明である。回答納期の算出根拠（在庫、入荷予定、出荷締め）、回答の記録と方法、回答期限を決める必要がある。

## Finding 14

- kind: AMBIGUOUS
- severity: INFO
- requirements: REQ-010

受注検索の受注日の範囲指定、条件の組合せ、取引先名の部分一致、並び順、件数が多い場合の表示方法、参照できる受注の範囲（自担当のみか全件か）を確認する必要がある。

## Finding 15

- kind: AMBIGUOUS
- severity: WARN
- requirements: REQ-011

注文請書の記載項目、様式、消費税の表示、出力できる状態（承認待ちや取消済みを除くか）、変更後の再発行の扱いを決める必要がある。

## Finding 16

- kind: MISSING
- severity: WARN
- requirements: REQ-012, REQ-029

REQ-029は発注の変更・取消を前提とするが、その機能要件がない。変更・取消できる条件（入荷前か、一部入荷後も可か）と担当者を定義する必要がある。仕入先へ送る発注書の出力要否も確認する。

## Finding 17

- kind: AMBIGUOUS
- severity: ERROR
- requirements: REQ-013

発注案の作成条件が未定義である。「少なくなった」の判定基準（商品ごとの発注点など）、入荷予定や引当の考慮、発注数量と仕入先の決め方、作成の時点、重複作成の防止、案を確認して発注にする手順を決める必要がある。

## Finding 18

- kind: AMBIGUOUS
- severity: WARN
- requirements: REQ-017, REQ-018

発注数量と入荷数量が異なる場合の後続処理が未定義である。分割入荷と発注残の管理、超過入荷の受入可否、不良品の扱い、差異として記録する項目、対応する担当者を決める必要がある。

## Finding 19

- kind: AMBIGUOUS
- severity: WARN
- requirements: REQ-014, REQ-015, REQ-016

取引先・仕入先・商品マスタの必須項目、形式、一意性（コード、重複登録の防止）、締め日の指定方法（末日など）、支払条件の形式、使わなくなったデータの削除・無効化の扱いが未定義である。

## Finding 20

- kind: AMBIGUOUS
- severity: WARN
- requirements: REQ-015, REQ-016, REQ-003

商品を登録・変更できる担当者が定められていない。また与信限度額は営業担当者が自由に変更でき、与信確認や承認を回避できる。商品管理の担当と、与信限度額の変更権限・承認・履歴の要否を決める必要がある。

## Finding 21

- kind: AMBIGUOUS
- severity: WARN
- requirements: REQ-021, REQ-016, REQ-023

取引先別単価を設定する担当者、適用期間の有無、未設定時に標準単価を表示するか、受注時に手で変更できるかが未定義である。単価の手修正を許す場合は、値引承認を回避できないかも確認する。

## Finding 22

- kind: AMBIGUOUS
- severity: WARN
- requirements: REQ-022, REQ-023

値引率の「自由に設定」の範囲が不明である。下限・上限（100%やマイナスの可否）、小数桁、金額の端数処理、10%判定の基準単価（取引先別単価か標準単価か）を決める必要がある。

## Finding 23

- kind: AMBIGUOUS
- severity: ERROR
- requirements: REQ-019

請求書の作成条件と内容が未定義である。締め期間の対象日（出荷日など）、消費税の計算と端数処理、繰越額の表示、二重請求の防止、発行後の訂正・再発行、作成の担当者と出力形式を決める必要がある。

## Finding 24

- kind: MISSING
- severity: WARN
- requirements: REQ-020

入金消込の前提となる入金データの登録・取込方法がなく、一部入金、複数請求書への充当、過入金、振込手数料などの差額、消込の取消も定義されていない。

## Finding 25

- kind: MISSING
- severity: ERROR
- requirements: REQ-028

利用者の認証（ログイン）と利用者・役割の管理機能がなく、役割ごとに許可する操作も未定義である。営業担当者、営業課長、購買、倉庫、経理などの役割と、機能ごとの参照・登録・変更・承認の権限表を定める必要がある。

## Finding 26

- kind: MISSING
- severity: WARN
- requirements: the whole project

通信の暗号化、パスワードの規則、不正アクセス対策、利用できる場所や端末などのセキュリティ要件がない。求める水準を決める必要がある。

## Finding 27

- kind: AMBIGUOUS
- severity: WARN
- requirements: REQ-025

画面の「快適な速度」は判定できない。対象の画面と処理、目標応答時間、想定する利用者数・同時接続数・データ件数を数値で決める必要がある。

## Finding 28

- kind: MISSING
- severity: WARN
- requirements: REQ-026, REQ-027

バックアップの保存期間・保管場所、障害時にどの時点まで戻すか、復旧までの目標時間、復元手順、障害監視と通知が定められていない。日次取得だけでよいかを含めて決める必要がある。

## Finding 29

- kind: AMBIGUOUS
- severity: WARN
- requirements: REQ-029

操作履歴の保存期間が「一定期間」で未定である。記録項目（操作者、日時、変更前後の値）、閲覧できる役割、改ざん防止も決める必要がある。承認、入金消込、与信限度額や単価の変更を対象に含めるかも確認する。

## Finding 30

- kind: MISSING
- severity: ERROR
- requirements: REQ-030, REQ-003

移行対象が受注と取引先データだけで、与信判定に必要な未回収額（請求・入金）や、商品、仕入先、在庫、発注残、取引先別単価が含まれていない。対象範囲、期間、項目の対応、移行時期、検証方法を決める必要がある。
